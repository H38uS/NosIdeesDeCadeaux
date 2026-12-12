package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Table typique : USER_CHANGE_PWD_REQUEST (à confirmer si un CREATE TABLE existe en script)
 * Colonnes (enum) : user_id, token_id, expiration
 */
public class UserChangePwdRequestRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();
    private static final String TABLE = "USER_CHANGE_PWD_REQUEST";

    private UserChangePwdRequestRepository() {
    }

    public static void insertRequest(int userId, int tokenId) {
        jdbc.update("""
                        INSERT INTO %s (user_id, token_id, expiration)
                        VALUES (:userId, :tokenId, DATE_ADD(NOW(), INTERVAL {4} DAY)))
                        """.formatted(TABLE),
                new MapSqlParameterSource()
                        .addValue("userId", userId)
                        .addValue("tokenId", tokenId));
    }

    public static boolean isAValidCombinaison(User user, Integer tokenId) {
        return jdbc.query("""
                        SELECT user_id FROM %s
                         WHERE token_id = :token
                           AND user_id = :userId
                           AND expiration > :now
                        """.formatted(TABLE),
                Map.of("token", tokenId, "now", Timestamp.valueOf(LocalDateTime.now()), "userId", user.getId()),
                (rs, i) -> rs.getInt("user_id")).stream().findFirst().isPresent();
    }

    public static void deleteAssociation(int userId) {
        jdbc.update("DELETE FROM " + TABLE + " WHERE user_id = :id", Map.of("id", userId));
    }

}