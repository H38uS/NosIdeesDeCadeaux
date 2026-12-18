package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.text.Comment;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.utils.date.MyDateFormatViewer;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class CommentsRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private static final RowMapper<Comment> MAPPER = (rs, i) -> {
        Comment c = new Comment();
        c.id = rs.getInt("id");
        c.setText(rs.getString("text"));
        c.creationDate = rs.getObject("written_on", LocalDateTime.class);
        c.updatedAt = rs.getObject("updatedAt", LocalDateTime.class);
        c.lastEditedOn = MyDateFormatViewer.formatMine(Optional.ofNullable(c.updatedAt).orElse(c.creationDate));
        Integer userId = rs.getObject("written_by", Integer.class);     // adapter
        if (userId != null) UsersRepository.getUser(userId).ifPresent(c::setWrittenBy);
        Integer ideaId = rs.getObject("idea_id", Integer.class);        // adapter
        if (ideaId != null) IdeesRepository.getIdea(ideaId).ifPresent(c::setIdea);
        return c;
    };

    private CommentsRepository() {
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
                SELECT DISTINCT u.* FROM USERS u
                  INNER JOIN COMMENTS c ON c.written_by = u.id
                 WHERE c.idea_id = :idea
                """, Map.of("idea", idea.getId()), UsersRepository.USER_MAPPER);
    }

    public static List<Comment> getCommentsOn(Idee idea) {
        return jdbc.query(
                "SELECT * FROM COMMENTS WHERE idea_id = :idea ORDER BY posted_on",
                Map.of("idea", idea.getId()), MAPPER);
    }

    public static Optional<Comment> getComment(int commentId) {
        List<Comment> list = jdbc.query(
                "SELECT * FROM COMMENTS WHERE id = :id", Map.of("id", commentId), MAPPER);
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