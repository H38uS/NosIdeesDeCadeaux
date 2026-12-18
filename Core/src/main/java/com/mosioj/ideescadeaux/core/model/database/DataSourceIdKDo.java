package com.mosioj.ideescadeaux.core.model.database;

import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.Optional;

public class DataSourceIdKDo {
    private final NamedParameterJdbcTemplate named = JdbcUtil.getJdbc();
    private final JdbcTemplate jdbc = named.getJdbcTemplate();

    public int selectCountStar(String query, Object... parameters) {
        return selectInt(query, parameters).orElse(0);
    }

    public Optional<Integer> selectInt(String query, Object... parameters) {
        List<Integer> list = jdbc.query(query, (rs, i) -> rs.getInt(1), parameters);
        return list.stream().findFirst();
    }

    public void executeUpdate(String query, Object... parameters) {
        jdbc.update(query, parameters);
    }

}
