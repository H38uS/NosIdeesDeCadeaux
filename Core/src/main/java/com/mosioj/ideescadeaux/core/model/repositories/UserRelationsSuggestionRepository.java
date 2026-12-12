package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.RelationSuggestion;
import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Table USER_RELATIONS_SUGGESTION
 * Colonnes : id, suggested_by, suggested_to, user_id, suggestion_date
 */
public class UserRelationsSuggestionRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private UserRelationsSuggestionRepository() {}

    public static boolean hasReceivedSuggestionOf(int suggestedTo, int userId) {
        Long c = jdbc.queryForObject("""
                SELECT COUNT(*) FROM USER_RELATIONS_SUGGESTION
                 WHERE suggested_to = :to AND user_id = :uid
                """, Map.of("to", suggestedTo, "uid", userId), Long.class);
        return c != null && c > 0;
    }

    public static void newSuggestion(User userMakingSuggestion, User toUser, User suggestedUser) {
        jdbc.update("""
                INSERT INTO USER_RELATIONS_SUGGESTION
                  (suggested_by, suggested_to, user_id, suggestion_date)
                VALUES (:by, :to, :user, :date)
                """,
                new MapSqlParameterSource()
                        .addValue("by", userMakingSuggestion.id)
                        .addValue("to", toUser.id)
                        .addValue("user", suggestedUser.id)
                        .addValue("date", LocalDateTime.now()));
    }

    public static List<RelationSuggestion> getUserSuggestions(User user) {
        return jdbc.query("""
                SELECT s.id, s.suggestion_date,
                       by_u.id AS by_id, by_u.email AS by_email, by_u.name AS by_name, by_u.avatar AS by_avatar,
                       sug.id AS sug_id, sug.email AS sug_email, sug.name AS sug_name, sug.avatar AS sug_avatar
                  FROM USER_RELATIONS_SUGGESTION s
                  INNER JOIN USERS by_u ON by_u.id = s.suggested_by
                  INNER JOIN USERS sug ON sug.id = s.user_id
                 WHERE s.suggested_to = :to
                """, Map.of("to", user.id), (rs, i) -> {
            User by = new User();
            by.id = rs.getInt("by_id");
            by.email = rs.getString("by_email");
            by.name = rs.getString("by_name");
            by.avatar = rs.getString("by_avatar");
            by.postLoad();

            User suggestion = new User();
            suggestion.id = rs.getInt("sug_id");
            suggestion.email = rs.getString("sug_email");
            suggestion.name = rs.getString("sug_name");
            suggestion.avatar = rs.getString("sug_avatar");
            suggestion.postLoad();

            RelationSuggestion rsug = new RelationSuggestion(by, user, suggestion);
            rsug.id = rs.getInt("id");
            return rsug;
        });
    }

    public static void removeIfExists(int suggestedTo, int userId) {
        jdbc.update("""
                DELETE FROM USER_RELATIONS_SUGGESTION
                 WHERE suggested_to = :to AND user_id = :id
                """, Map.of("to", suggestedTo, "id", userId));
    }
}