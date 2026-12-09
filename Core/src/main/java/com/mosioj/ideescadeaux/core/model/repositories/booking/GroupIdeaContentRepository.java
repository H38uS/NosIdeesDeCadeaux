package com.mosioj.ideescadeaux.core.model.repositories.booking;

import com.mosioj.ideescadeaux.core.model.entities.IdeaGroup;
import com.mosioj.ideescadeaux.core.model.entities.IdeaGroupContent;
import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.repositories.UsersRepository;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class GroupIdeaContentRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();
    private static final String TABLE = "GROUPE_KDO_CONTENT";

    private static RowMapper<IdeaGroupContent> mapper(IdeaGroup group) {
        return (rs, i) -> {
            User user = UsersRepository.getUser(rs.getInt("user_id")).orElse(null);
            IdeaGroupContent c = new IdeaGroupContent(group, user, rs.getDouble("price"));
            c.id_content = rs.getInt("id_content ");
            c.setJoinDate(rs.getObject("join_date", LocalDateTime.class));
            return c;
        };
    }

    private GroupIdeaContentRepository() {
    }

    public static List<IdeaGroupContent> getContentOf(IdeaGroup group) {
        return jdbc.query(
                "SELECT * FROM " + TABLE + " WHERE group_id = :gid",
                Map.of("gid", group.getId()), mapper(group));
    }

    public static Optional<IdeaGroupContent> getParticipationOf(IdeaGroup group, User user) {
        List<IdeaGroupContent> list = jdbc.query(
                "SELECT * FROM " + TABLE + " WHERE group_id = :gid AND user_id = :uid",
                Map.of("gid", group.getId(), "uid", user.getId()), mapper(group));
        return list.stream().findFirst();
    }

    public static void addNewAmount(IdeaGroup group, User user, double amount) {
        jdbc.update("""
                        INSERT INTO %s (group_id, user_id, amount) VALUES (:gid, :uid, :amount)
                        """.formatted(TABLE),
                new MapSqlParameterSource()
                        .addValue("gid", group.getId())
                        .addValue("uid", user.getId())
                        .addValue("amount", amount));
        group.getShares().add(new IdeaGroupContent(group, user, amount));
    }

    public static void updateAmount(IdeaGroup group, User user, double newAmount) {
        jdbc.update("""
                        UPDATE %s SET amount = :amount WHERE group_id = :gid AND user_id = :uid
                        """.formatted(TABLE),
                Map.of("amount", newAmount, "gid", group.getId(), "uid", user.getId()));
        getParticipationOf(group, user).ifPresent(p -> p.setAmount(newAmount));
    }

    public static void removeParticipationTo(IdeaGroup group) {
        jdbc.update("DELETE FROM " + TABLE + " WHERE group_id = :gid", Map.of("gid", group.getId()));
        group.getShares().clear();
    }

    public static void removeParticipationOfTo(IdeaGroup group, User user) {
        jdbc.update("DELETE FROM " + TABLE + " WHERE group_id = :gid AND user_id = :uid",
                Map.of("gid", group.getId(), "uid", user.getId()));
        group.getShares().remove(new IdeaGroupContent(group, user, 0));
    }
}