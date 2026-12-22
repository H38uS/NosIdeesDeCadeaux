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
        // 1) JNDI (WebApp / Tomcat uniquement)
        try {
            DataSource ds = (DataSource) new InitialContext()
                    .lookup("java:comp/env/jdbc/web-db");
            if (ds != null) {
                return ds;
            }
        } catch (Exception ignored) {
            // hors Tomcat → suite
        }

        // 2) System properties (-D...) puis env, puis jdbc.properties
        Properties props = load();
        String url = first(
                System.getProperty("db.url"),
                System.getenv("DB_URL"),
                props.getProperty("db.url"));
        String user = first(
                System.getProperty("db.username"),
                System.getenv("DB_USERNAME"),
                props.getProperty("db.username"));
        String pass = first(
                System.getProperty("db.password"),
                System.getenv("DB_PASSWORD"),
                props.getProperty("db.password"));

        if (url == null || url.isBlank()) {
            throw new ExceptionInInitializerError(
                    "Ni JNDI, ni DB_URL/-Ddb.url, ni jdbc.properties");
        }
        url = url.replace("&amp;", "&").trim();
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
        ds.setUrl(url);
        ds.setUsername(user);
        ds.setPassword(pass != null ? pass : "");
        return ds;
    }

    private static String first(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    private static Properties load() {
        Properties p = new Properties();
        // Classpath : en test, test-classes est avant classes → jdbc.properties TEST
        try (InputStream in = JdbcUtil.class.getClassLoader()
                .getResourceAsStream("test-jdbc.properties")) {
            if (in != null) {
                p.load(in);
            }
        } catch (Exception ignored) {
        }
        return p;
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
            try {
                con.rollback();
            } catch (SQLException ignored) {
            }
            throw new RuntimeException(e);
        } finally {
            DataSourceUtils.releaseConnection(con, ds);
        }
    }

    public static void doInTransaction(Runnable work) {
        doInTransaction(jdbc -> {
            work.run();
            return null;
        });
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