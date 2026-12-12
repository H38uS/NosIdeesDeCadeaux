package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.RelationRequest;
import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Table USER_RELATION_REQUESTS
 * Colonnes : id, sent_by_user, sent_to_user, request_date
 */
public class UserRelationRequestsRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private UserRelationRequestsRepository() {}

    public static boolean associationExists(User sentBy, User sentTo) {
        Long c = jdbc.queryForObject("""
                SELECT COUNT(*) FROM USER_RELATION_REQUESTS
                 WHERE sent_by_user = :by AND sent_to_user = :to
                """, Map.of("by", sentBy.id, "to", sentTo.id), Long.class);
        return c != null && c > 0;
    }

    public static List<RelationRequest> getRequests(int userId) {
        return jdbc.query("""
                SELECT r.id, r.request_date,
                       by_u.id AS by_id, by_u.email AS by_email, by_u.name AS by_name, by_u.avatar AS by_avatar,
                       to_u.id AS to_id, to_u.email AS to_email, to_u.name AS to_name, to_u.avatar AS to_avatar
                  FROM USER_RELATION_REQUESTS r
                  INNER JOIN USERS by_u ON by_u.id = r.sent_by_user
                  INNER JOIN USERS to_u ON to_u.id = r.sent_to_user
                 WHERE r.sent_to_user = :id
                 ORDER BY r.request_date DESC
                """, Map.of("id", userId), (rs, i) -> {
            User by = new User();
            by.id = rs.getInt("by_id");
            by.email = rs.getString("by_email");
            by.name = rs.getString("by_name");
            by.avatar = rs.getString("by_avatar");
            by.postLoad();

            User to = new User();
            to.id = rs.getInt("to_id");
            to.email = rs.getString("to_email");
            to.name = rs.getString("to_name");
            to.avatar = rs.getString("to_avatar");
            to.postLoad();

            RelationRequest req = new RelationRequest(by, to);
            req.id = rs.getInt("id");
            req.request_date = rs.getObject("request_date", LocalDateTime.class);
            return req;
        });
    }

    public static void insertRequest(User sentBy, User sentTo) {
        jdbc.update("""
                INSERT INTO USER_RELATION_REQUESTS (sent_by_user, sent_to_user, request_date)
                VALUES (:by, :to, :date)
                """,
                new MapSqlParameterSource()
                        .addValue("by", sentBy.id)
                        .addValue("to", sentTo.id)
                        .addValue("date", LocalDateTime.now()));
    }

    public static void deleteAssociation(User sentBy, User sentTo) {
        jdbc.update("""
                DELETE FROM USER_RELATION_REQUESTS
                 WHERE sent_by_user = :by AND sent_to_user = :to
                """, Map.of("by", sentBy.id, "to", sentTo.id));
    }

    public static void cancel(User sentBy, User sentTo) {
        deleteAssociation(sentBy, sentTo);
    }
}