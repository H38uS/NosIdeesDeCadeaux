package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.Priority;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class PrioritiesRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    public static final RowMapper<Priority> MAPPER = (rs, i) -> {
        Priority p = new Priority();
        p.id = rs.getInt("id");
        p.name = rs.getString("nom");
        p.order = rs.getInt("ordre");
        p.image = rs.getString("image");
        return p;
    };

    private PrioritiesRepository() {}

    public static List<Priority> getPriorities() {
        return jdbc.query("SELECT * FROM PRIORITES ORDER BY ordre DESC", MAPPER);
    }

    public static Optional<Priority> getPriority(int id) {
        List<Priority> list = jdbc.query(
                "SELECT * FROM PRIORITES WHERE id = :id", Map.of("id", id), MAPPER);
        return list.stream().findFirst();
    }
}