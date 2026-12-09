package com.mosioj.ideescadeaux.core.model.repositories.booking;

import com.mosioj.ideescadeaux.core.model.entities.IdeaGroup;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class GroupIdeaRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private static final String TABLE = "GROUP_IDEA";

    public static final RowMapper<IdeaGroup> MAPPER = (rs, i) -> {
        IdeaGroup g = new IdeaGroup();
        g.id = rs.getInt("id");
        // autres colonnes éventuelles (total, etc.) selon l'entité
        g.setShares(GroupIdeaContentRepository.getContentOf(g));
        return g;
    };

    private GroupIdeaRepository() {}

    public static Optional<IdeaGroup> getGroup(int id) {
        List<IdeaGroup> list = jdbc.query(
                "SELECT * FROM " + TABLE + " WHERE id = :id", Map.of("id", id), MAPPER);
        return list.stream().findFirst();
    }

    public static IdeaGroup create() {
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("INSERT INTO " + TABLE + " () VALUES ()", // ou colonnes minimales
                new MapSqlParameterSource(), kh, new String[]{"id"});
        IdeaGroup g = new IdeaGroup();
        g.id = Objects.requireNonNull(kh.getKey()).intValue();
        return g;
    }

    public static void deleteGroup(IdeaGroup group) {
        if (group == null) return;
        JdbcUtil.doInTransaction(() -> {
            GroupIdeaContentRepository.removeParticipationTo(group);
            jdbc.update("DELETE FROM " + TABLE + " WHERE id = :id", Map.of("id", group.getId()));
        });
    }

    public static void deleteEmptyGroups() {
        jdbc.update("""
            DELETE FROM GROUP_IDEA g
             WHERE NOT EXISTS (
               SELECT 1 FROM GROUPE_KDO_CONTENT c WHERE c.group_id = g.id
             )
            """, Map.of());
    }

}