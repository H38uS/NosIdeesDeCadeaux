package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.model.entities.text.Question;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class QuestionsRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private QuestionsRepository() {
    }

    public static Question addQuestion(User user, Idee idea, String text) {
        LocalDateTime now = LocalDateTime.now();
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
                        INSERT INTO QUESTIONS (text, written_by, idea_id, written_on)
                        VALUES (:text, :uid, :iid, :on)
                        """,
                new MapSqlParameterSource()
                        .addValue("text", text)
                        .addValue("uid", user.id)
                        .addValue("iid", idea.getId())
                        .addValue("on", now),
                kh, new String[]{"id"});
        Question q = new Question(Objects.requireNonNull(kh.getKey()).intValue(), user, idea, now);
        q.setText(text);
        return q;
    }

    public static List<Question> getQuestionsOn(Idee idea) {
        return jdbc.query("""
                        SELECT q.id, q.text, q.written_on, q.updatedAt,
                               u.id AS u_id, u.email AS u_email, u.name AS u_name, u.avatar AS u_avatar
                          FROM QUESTIONS q
                          INNER JOIN USERS u ON u.id = q.written_by
                         WHERE q.idea_id = :iid
                         ORDER BY q.written_on
                        """,
                Map.of("iid", idea.getId()),
                (rs, i) -> {
                    User u = new User();
                    u.id = rs.getInt("u_id");
                    u.email = rs.getString("u_email");
                    u.name = rs.getString("u_name");
                    u.avatar = rs.getString("u_avatar");
                    u.postLoad();
                    Question q = new Question(rs.getInt("id"), u, idea, rs.getObject("written_on", LocalDateTime.class));
                    q.setText(rs.getString("text"));
                    q.updatedAt = rs.getObject("updatedAt", LocalDateTime.class);
                    return q;
                });
    }

    public static Optional<Question> getQuestion(int id) {
        List<Question> list = jdbc.query("""
                SELECT q.id, q.text, q.written_on, q.updatedAt, q.idea_id,
                       u.id AS u_id, u.email AS u_email, u.name AS u_name, u.avatar AS u_avatar
                  FROM QUESTIONS q
                  INNER JOIN USERS u ON u.id = q.written_by
                 WHERE q.id = :id
                """, Map.of("id", id), (rs, i) -> {
            User u = new User();
            u.id = rs.getInt("u_id");
            u.email = rs.getString("u_email");
            u.name = rs.getString("u_name");
            u.avatar = rs.getString("u_avatar");
            u.postLoad();
            int ideaId = rs.getInt("idea_id");
            Idee idea = IdeesRepository.getIdea(ideaId).or(() -> IdeesRepository.getDeletedIdea(ideaId)).orElse(null);
            Question q = new Question(rs.getInt("id"), u, idea, rs.getObject("written_on", LocalDateTime.class));
            q.setText(rs.getString("text"));
            q.updatedAt = rs.getObject("updatedAt", LocalDateTime.class);
            return q;
        });
        return list.stream().findFirst();
    }

    public static void delete(Question q) {
        jdbc.update("DELETE FROM QUESTIONS WHERE id = :id", Map.of("id", q.id));
    }

    public static void deleteAll(User user) {
        jdbc.update("DELETE FROM QUESTIONS WHERE written_by = :id", Map.of("id", user.id));
    }

}