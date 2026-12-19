package com.mosioj.ideescadeaux.core.model.repositories.booking;

import com.mosioj.ideescadeaux.core.model.entities.IdeaGroup;
import com.mosioj.ideescadeaux.core.model.entities.IdeaGroupContent;
import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDateTime;
import java.util.*;

public class GroupIdeaContentRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private GroupIdeaContentRepository() {
    }

    /**
     * Jointure USER — pas de sous-requête.
     * Colonnes : id_content, group_id, user_id, price, join_date
     */
    private static RowMapper<IdeaGroupContent> mapper(IdeaGroup group) {
        return (rs, i) -> {
            User user = new User(rs.getInt("u_id"),
                    rs.getString("u_name"),
                    rs.getString("u_email"),
                    rs.getString("u_avatar"));
            IdeaGroupContent c = new IdeaGroupContent(group, user, rs.getDouble("price"));
            c.id_content = rs.getInt("id_content");
            c.setJoinDate(rs.getObject("join_date", LocalDateTime.class));
            return c;
        };
    }

    private static final String SELECT_WITH_USER = """
            SELECT c.id_content, c.group_id, c.user_id, c.price, c.join_date,
                   u.id AS u_id, u.email AS u_email, u.name AS u_name, u.avatar AS u_avatar
              FROM GROUP_IDEA_CONTENT c
              INNER JOIN USERS u ON u.id = c.user_id
            """;

    /**
     * Charge les parts de plusieurs groupes en 1 requête (JOIN user).
     */
    public static Map<Integer, Set<IdeaGroupContent>> getContentOf(Collection<Integer> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) {
            return Map.of();
        }
        Map<Integer, Set<IdeaGroupContent>> byGroup = new HashMap<>();
        for (Integer id : groupIds) {
            byGroup.put(id, new LinkedHashSet<>());
        }
        jdbc.query(
                SELECT_WITH_USER + " WHERE c.group_id IN (:ids)",
                Map.of("ids", groupIds),
                rs -> {
                    int gid = rs.getInt("group_id");
                    // group stub pour le mapper existant
                    IdeaGroup g = new IdeaGroup(gid, 0);
                    IdeaGroupContent content = mapper(g).mapRow(rs, 0);
                    byGroup.computeIfAbsent(gid, k -> new LinkedHashSet<>()).add(content);
                });
        return byGroup;
    }

    public static Optional<IdeaGroupContent> getParticipationOf(IdeaGroup group, User user) {
        return jdbc.query(
                SELECT_WITH_USER + " WHERE c.group_id = :gid AND c.user_id = :uid",
                Map.of("gid", group.id, "uid", user.id),
                mapper(group)).stream().findFirst();
    }

    public static void addNewAmount(IdeaGroup group, User user, double amount) {
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("""
                        INSERT INTO GROUP_IDEA_CONTENT (group_id, user_id, price, join_date)
                        VALUES (:gid, :uid, :price, :joinDate)
                        """,
                new MapSqlParameterSource()
                        .addValue("gid", group.id)
                        .addValue("uid", user.id)
                        .addValue("price", amount)
                        .addValue("joinDate", now));
        IdeaGroupContent participation = new IdeaGroupContent(group, user, amount);
        participation.setJoinDate(now);
        group.getShares().add(participation);
    }

    public static void updateAmount(IdeaGroup group, User user, double newAmount) {
        jdbc.update("""
                        UPDATE GROUP_IDEA_CONTENT
                           SET price = :price, join_date = :joinDate
                         WHERE group_id = :gid AND user_id = :uid
                        """,
                new MapSqlParameterSource()
                        .addValue("price", newAmount)
                        .addValue("joinDate", LocalDateTime.now())
                        .addValue("gid", group.id)
                        .addValue("uid", user.id));
        getParticipationOf(group, user).ifPresent(p -> p.setAmount(newAmount));
    }

    public static void removeParticipationTo(IdeaGroup group) {
        jdbc.update("DELETE FROM GROUP_IDEA_CONTENT WHERE group_id = :gid",
                Map.of("gid", group.id));
        group.getShares().clear();
    }

    public static void removeParticipationOfTo(IdeaGroup group, User user) {
        jdbc.update("""
                DELETE FROM GROUP_IDEA_CONTENT
                 WHERE group_id = :gid AND user_id = :uid
                """, Map.of("gid", group.id, "uid", user.id));
        group.getShares().remove(new IdeaGroupContent(group, user, 0));
    }
}