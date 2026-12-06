package com.mosioj.ideescadeaux.core.model.database;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.PreparedStatement;
import java.sql.Statement;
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

    public int executeUpdate(String query, Object... parameters) {
        return jdbc.update(query, parameters);
    }

    public void executeInsert(String query, Object... parameters) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(query, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < parameters.length; i++) {
                Object p = parameters[i];
                if (p instanceof User u) ps.setObject(i + 1, u.getId());
                else if (p instanceof Idee idea) ps.setObject(i + 1, idea.getId());
                else ps.setObject(i + 1, p);
            }
            return ps;
        }, kh);
        Number key = kh.getKey();
        if (key != null) {
            key.intValue();
        }
    }

    public boolean doesReturnRows(String query, Object... parameters) {
        return selectInt("select 1 from dual where exists ( " + query + " )", parameters).isPresent();
    }
}
