package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.UserRole;
import com.mosioj.ideescadeaux.core.model.repositories.booking.GroupIdeaRepository;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

public class UsersRepository {

    public static final String TABLE_NAME = "USERS";
    private static final Logger logger = LogManager.getLogger(UsersRepository.class);
    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    public static final RowMapper<User> USER_MAPPER_LIGHT = (rs, i) -> {
        User u = new User(rs.getInt("id"),
                rs.getString("name"),
                rs.getString("email"),
                rs.getObject("birthday", LocalDate.class),
                rs.getString("avatar"));
        u.setPassword(rs.getString("password"));
        u.setLastLogin(rs.getObject("last_login", LocalDateTime.class));
        u.setCreationDate(rs.getObject("creation_date", LocalDateTime.class));
        u.setUpdatedAt(rs.getObject("updatedAt", LocalDateTime.class));
        return u;
    };

    public static final RowMapper<User> USER_MAPPER = (rs, i) -> {
        User u = USER_MAPPER_LIGHT.mapRow(rs, i);
        Objects.requireNonNull(u).setRoles(new HashSet<>(loadRoles(u)));
        return u;
    };

    private UsersRepository() {
    }

    private static List<UserRole> loadRoles(User user) {
        return jdbc.query(
                "SELECT id, role FROM USER_ROLES WHERE email = :email",
                Map.of("email", user.email),
                (rs, i) -> {
                    UserRole r = new UserRole(user, UserRole.RoleName.valueOf(rs.getString("role")));
                    r.id = rs.getInt("id");
                    return r;
                });
    }

    public static int addNewPersonne(String email, String digestedPwd, String name) {
        return JdbcUtil.doInTransaction(j -> {
            LocalDateTime now = LocalDateTime.now();
            KeyHolder kh = new GeneratedKeyHolder();
            j.update("""
                            INSERT INTO USERS (email, name, password, avatar, creation_date, updatedAt)
                            VALUES (:email, :name, :password, 'default.png', :created, :updated)
                            """,
                    new MapSqlParameterSource()
                            .addValue("email", email)
                            .addValue("name", name)
                            .addValue("password", digestedPwd)
                            .addValue("created", now)
                            .addValue("updated", now),
                    kh, new String[]{"id"});
            Number key = kh.getKey();
            if (key == null) return -1;
            j.update("INSERT INTO USER_ROLES (email, role) VALUES (:email, :role)",
                    Map.of("email", email, "role", UserRole.RoleName.ROLE_USER.name()));
            return key.intValue();
        });
    }

    public static Optional<User> getUser(String email) {
        if (email == null) return Optional.empty();
        return jdbc.query("SELECT * FROM USERS WHERE email = :email",
                Map.of("email", email), USER_MAPPER).stream().findFirst();
    }

    public static Optional<User> getUser(Integer id) {
        if (id == null) return Optional.empty();
        return jdbc.query("SELECT * FROM USERS WHERE id = :id",
                Map.of("id", id), USER_MAPPER).stream().findFirst();
    }

    public static List<User> getUserFromNameOrEmail(String nameOrEmail) {
        return jdbc.query("SELECT * FROM USERS WHERE email = :v OR name = :v",
                Map.of("v", nameOrEmail), USER_MAPPER);
    }

    public static List<User> getAllAdmins() {
        return jdbc.query("""
                SELECT u.* FROM USERS u
                  INNER JOIN USER_ROLES r ON r.email = u.email
                 WHERE r.role = 'ROLE_ADMIN'
                 ORDER BY u.creation_date DESC
                """, USER_MAPPER);
    }

    public static List<User> getAllUsers() {
        return jdbc.query("SELECT * FROM USERS ORDER BY creation_date DESC", USER_MAPPER);
    }

    public static List<User> getUsers(String pNameToMatch, int userIdToSkip,
                                      boolean selectOnlyNonFriends, int firstRow, int limit) {
        logger.debug("Getting users from search token: ''{}'' for user {}.", pNameToMatch, userIdToSkip);
        String nameToMatch = JdbcUtil.sanitizeSQLLike(pNameToMatch);
        StringBuilder sql = new StringBuilder("""
                SELECT u.* FROM USERS u
                 WHERE (LOWER(u.name) LIKE :name ESCAPE '!'
                     OR LOWER(u.email) LIKE :name ESCAPE '!')
                   AND u.id <> :skip
                """);
        if (selectOnlyNonFriends) {
            sql.append("""
                       AND NOT EXISTS (
                         SELECT 1 FROM USER_RELATIONS
                          WHERE first_user = :skip AND second_user = u.id
                       )
                    """);
        }
        sql.append(" ORDER BY u.name, u.email, u.id LIMIT :limit OFFSET :offset");
        return jdbc.query(sql.toString(),
                new MapSqlParameterSource()
                        .addValue("name", nameToMatch)
                        .addValue("skip", userIdToSkip)
                        .addValue("limit", limit)
                        .addValue("offset", firstRow),
                USER_MAPPER);
    }

    public static long getTotalUsers(String nameToMatch, int userIdToSkip, boolean selectOnlyNonFriends) {
        String theName = JdbcUtil.sanitizeSQLLike(nameToMatch);
        String sql = """
                SELECT COUNT(*) FROM USERS u
                 WHERE (u.name LIKE :name ESCAPE '!' OR u.email LIKE :name ESCAPE '!')
                   AND u.id <> :id
                """;
        if (selectOnlyNonFriends) {
            sql += """
                       AND NOT EXISTS (
                         SELECT 1 FROM USER_RELATIONS
                          WHERE first_user = :id AND second_user = u.id
                       )
                    """;
        }
        Long c = jdbc.queryForObject(sql, Map.of("name", theName, "id", userIdToSkip), Long.class);
        return c == null ? 0 : c;
    }

    public static void update(User user) {
        jdbc.update("""
                        UPDATE USERS SET
                          name = :name, password = :password, avatar = :avatar,
                          birthday = :birthday, last_login = :lastLogin, updatedAt = :updated
                        WHERE id = :id
                        """,
                new MapSqlParameterSource()
                        .addValue("id", user.id)
                        .addValue("name", user.name)
                        .addValue("password", user.getPassword())
                        .addValue("avatar", user.avatar)
                        .addValue("birthday", user.getBirthday().orElse(null))
                        .addValue("lastLogin", user.getLastLoginRaw())
                        .addValue("updated", LocalDateTime.now()));
    }

    public static void deleteUser(User user) throws SQLException {
        logger.info("Suppression de {}...", user);
        final int userId = user.id;

        CommentsRepository.deleteAll(user);
        NotificationsRepository.terminator().whereOwner(user).terminates();
        ParentRelationshipRepository.deleteAllRelationForUser(userId);
        QuestionsRepository.deleteAll(user);
        UserChangePwdRequestRepository.deleteAssociation(userId);
        UserParametersRepository.deleteAllUserParameters(userId);

        JdbcUtil.doInTransaction(() -> {
            jdbc.update("DELETE FROM IDEES WHERE owner = :id", Map.of("id", userId));
            jdbc.update("UPDATE IDEES SET reserve = NULL, reserve_le = NULL WHERE reserve = :id",
                    Map.of("id", userId));
            jdbc.update("""
                    DELETE FROM USER_RELATIONS_SUGGESTION
                     WHERE suggested_by = :id OR suggested_to = :id OR user_id = :id
                    """, Map.of("id", userId));
            jdbc.update("""
                    DELETE FROM USER_RELATION_REQUESTS
                     WHERE sent_by_user = :id OR sent_to_user = :id
                    """, Map.of("id", userId));
            jdbc.update("""
                    DELETE FROM USER_RELATIONS
                     WHERE first_user = :id OR second_user = :id
                    """, Map.of("id", userId));
            jdbc.update("DELETE FROM GROUP_IDEA_CONTENT WHERE user_id = :id", Map.of("id", userId));
            GroupIdeaRepository.deleteEmptyGroups();
            jdbc.update("DELETE FROM USER_ROLES WHERE email = :email", Map.of("email", user.email));
            jdbc.update("DELETE FROM USERS WHERE id = :id", Map.of("id", userId));
        });
    }

    public static void touch(String email) {
        getUser(email).ifPresent(u -> {
            u.touchLastLogin();
            update(u);
        });
    }
}