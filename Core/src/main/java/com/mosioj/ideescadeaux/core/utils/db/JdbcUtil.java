package com.mosioj.ideescadeaux.core.utils.db;

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.naming.InitialContext;
import javax.sql.DataSource;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;
import java.util.function.Function;

public final class JdbcUtil {

    private static final NamedParameterJdbcTemplate JDBC = new NamedParameterJdbcTemplate(resolveDataSource());

    private JdbcUtil() {}

    public static NamedParameterJdbcTemplate getJdbc() {
        return JDBC;
    }

    private static DataSource resolveDataSource() {
        // 1) JNDI (PROD / Tomcat)
        try {
            DataSource ds = (DataSource) new InitialContext()
                    .lookup("java:comp/env/jdbc/web-db");
            if (ds != null) {
                return ds;
            }
        } catch (Exception ignored) {
            // pas dans Tomcat → fallback propriétés
        }

        // 2) Propriétés (tests + run main hors Tomcat)
        Properties props = load();
        String url = first(System.getProperty("db.url"), props.getProperty("db.url"));
        String user = first(System.getProperty("db.username"), props.getProperty("db.username"));
        String pass = first(System.getProperty("db.password"), props.getProperty("db.password"));

        if (url == null || url.isBlank()) {
            throw new ExceptionInInitializerError(
                    "Ni JNDI jdbc/web-db ni db.url (jdbc.properties / -Ddb.url)");
        }
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
        ds.setUrl(url);
        ds.setUsername(user);
        ds.setPassword(pass != null ? pass : "");
        return ds;
    }

    private static Properties load() {
        Properties p = new Properties();
        // Classpath : en test, test-classes est avant classes → jdbc.properties TEST
        try (InputStream in = JdbcUtil.class.getClassLoader()
                .getResourceAsStream("test-jdbc.properties")) {
            if (in != null) {
                p.load(in);
            }
        } catch (Exception ignored) {}
        return p;
    }

    private static String first(String a, String b) {
        if (a != null && !a.isBlank()) return a;
        if (b != null && !b.isBlank()) return b;
        return null;
    }

    public static <T> T doInTransaction(Function<NamedParameterJdbcTemplate, T> work) {
        DataSource ds = JDBC.getJdbcTemplate().getDataSource();
        assert ds != null;
        Connection con = DataSourceUtils.getConnection(ds);
        try {
            con.setAutoCommit(false);
            T result = work.apply(JDBC);
            con.commit();
            return result;
        } catch (Exception e) {
            try { con.rollback(); } catch (SQLException ignored) {}
            throw new RuntimeException(e);
        } finally {
            DataSourceUtils.releaseConnection(con, ds);
        }
    }

    public static void doInTransaction(Runnable work) {
        doInTransaction(jdbc -> { work.run(); return null; });
    }

    public static String sanitizeSQLLike(String parameter) {
        String s = parameter
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_")
                .replace("[", "![");
        return "%" + s.toLowerCase() + "%";
    }
}