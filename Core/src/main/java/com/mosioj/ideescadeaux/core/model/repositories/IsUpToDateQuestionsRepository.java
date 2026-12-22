package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.Map;

public class IsUpToDateQuestionsRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private IsUpToDateQuestionsRepository() {}

    public static void add(User user, Idee idea) {
        jdbc.update("""
                INSERT INTO IS_UP_TO_DATE (idee_id, user_id) VALUES (:idee, :user)
                """, Map.of("idee", idea.getId(), "user", user.id));
    }

    public static void remove(User user, Idee idea) {
        jdbc.update("""
                DELETE FROM IS_UP_TO_DATE WHERE idee_id = :idee AND user_id = :user
                """, Map.of("idee", idea.getId(), "user", user.id));
    }

    public static void removeAll(Idee idea) {
        jdbc.update("DELETE FROM IS_UP_TO_DATE WHERE idee_id = :idee", Map.of("idee", idea.getId()));
    }

    public static boolean exists(User user, Idee idea) {
        Long c = jdbc.queryForObject("""
                SELECT COUNT(*) FROM IS_UP_TO_DATE WHERE idee_id = :idee AND user_id = :user
                """, Map.of("idee", idea.getId(), "user", user.id), Long.class);
        return c != null && c > 0;
    }
}