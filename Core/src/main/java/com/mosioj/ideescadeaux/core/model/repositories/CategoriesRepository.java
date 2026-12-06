package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.Categorie;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class CategoriesRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private static final RowMapper<Categorie> MAPPER = (rs, i) ->
            new Categorie(rs.getString("nom"),
                    rs.getString("image"),
                    rs.getString("alt"),
                    rs.getString("type"));

    private CategoriesRepository() {}

    public static List<Categorie> getCategories() {
        return jdbc.query("SELECT nom, image, alt, type FROM CATEGORIES ORDER BY nom", MAPPER);
    }

    public static Optional<Categorie> getCategory(String type) {
        if (type == null) return Optional.empty();
        List<Categorie> list = jdbc.query(
                "SELECT nom, image, alt, type FROM CATEGORIES WHERE type = :type",
                Map.of("type", type), MAPPER);
        return list.stream().findFirst();
    }
}