package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.text.Comment;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.utils.date.MyDateFormatViewer;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class CommentsRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private static final String SELECT = """
            SELECT c.id, c.text, c.written_on, c.updatedAt, c.idea_id,
                   u.id AS u_id, u.name AS u_name, u.email AS u_email, u.avatar AS u_avatar
              FROM COMMENTS c
              INNER JOIN USERS u ON u.id = c.written_by
            """;

    private CommentsRepository() {}

    private static Comment map(ResultSet rs, Idee ideaOrNull) throws SQLException {
        Comment c = new Comment();
        c.id = rs.getInt("id");
        c.setText(rs.getString("text"));
        c.creationDate = rs.getObject("written_on", LocalDateTime.class);
        c.updatedAt = rs.getObject("updatedAt", LocalDateTime.class);
        c.lastEditedOn = MyDateFormatViewer.formatMine(
                Optional.ofNullable(c.updatedAt).orElse(c.creationDate));
        c.writtenBy = new User(
                rs.getInt("u_id"),
                rs.getString("u_name"),
                rs.getString("u_email"),
                rs.getString("u_avatar"));
        if (ideaOrNull != null) {
            c.idea = ideaOrNull;
        }
        // Pas d'IdeesRepository.getIdea ici
        return c;
    }

    public static Comment addComment(User user, Idee idea, String text) {
        LocalDateTime now = LocalDateTime.now();
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO COMMENTS (text, written_by, idea_id, written_on)
                VALUES (:text, :user, :idea, :written_on)
                """,
                new MapSqlParameterSource()
                        .addValue("text", text)
                        .addValue("user", user.getId())
                        .addValue("idea", idea.getId())
                        .addValue("written_on", now),
                kh, new String[]{"id"});
        Comment c = new Comment();
        c.id = Objects.requireNonNull(kh.getKey()).intValue();
        c.setText(text);
        c.writtenBy = user;
        c.idea = idea;
        c.creationDate = now;
        return c;
    }

    public static List<User> getUserListOnComment(Idee idea) {
        return jdbc.query("""
                SELECT DISTINCT u.id, u.name, u.email, u.avatar, u.birthday, u.password,
                       u.last_login, u.creation_date, u.updatedAt
                  FROM USERS u
                  INNER JOIN COMMENTS c ON c.written_by = u.id
                 WHERE c.idea_id = :idea
                """, Map.of("idea", idea.getId()), UsersRepository.USER_MAPPER_LIGHT);
    }

    public static List<Comment> getCommentsOn(Idee idea) {
        return jdbc.query(
                SELECT + " WHERE c.idea_id = :idea ORDER BY c.written_on",
                Map.of("idea", idea.getId()),
                (rs, i) -> map(rs, idea));
    }

    public static Optional<Comment> getComment(int commentId) {
        List<Comment> list = jdbc.query(
                SELECT + " WHERE c.id = :id",
                Map.of("id", commentId),
                (rs, i) -> map(rs, null));
        return list.stream().findFirst();
    }

    public static void delete(Comment comment) {
        jdbc.update("DELETE FROM COMMENTS WHERE id = :id", Map.of("id", comment.getId()));
    }

    public static void deleteAll(User user) {
        jdbc.update("DELETE FROM COMMENTS WHERE written_by = :id", Map.of("id", user.getId()));
    }

    public static void deleteAll(Idee idea) {
        jdbc.update("DELETE FROM COMMENTS WHERE idea_id = :id", Map.of("id", idea.getId()));
    }
}