package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

public class UserRelationsRepository {

    private static final Logger logger = LogManager.getLogger(UserRelationsRepository.class);
    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private UserRelationsRepository() {}

    private static User mapUser(ResultSet rs) throws java.sql.SQLException {
        User u = new User();
        u.id = rs.getInt("u_" + "id");
        u.email = rs.getString("u_" + "email");
        u.name = rs.getString("u_" + "name");
        u.avatar = rs.getString("u_" + "avatar");
        u.setPassword(rs.getString("u_" + "password"));
        u.setBirthday(rs.getObject("u_" + "birthday", java.time.LocalDate.class));
        u.setLastLogin(rs.getObject("u_" + "last_login", LocalDateTime.class));
        u.setCreationDate(rs.getObject("u_" + "creation_date", LocalDateTime.class));
        u.setUpdatedAt(rs.getObject("u_" + "updatedAt", LocalDateTime.class));
        u.postLoad();
        return u;
    }

    private static final String USER_COLS = """
            u.id AS u_id, u.email AS u_email, u.name AS u_name, u.avatar AS u_avatar,
            u.password AS u_password, u.birthday AS u_birthday, u.last_login AS u_last_login,
            u.creation_date AS u_creation_date, u.updatedAt AS u_updatedAt
            """;

    public static Set<User> getCloseBirthday(User user, int inNbDaysMax) {
        return getAllUsersInRelation(user).stream()
                .filter(u -> u.nbDaysBeforeBirthday <= inNbDaysMax)
                .collect(Collectors.toSet());
    }

    public static Set<User> getBirthday(int inNbDays) {
        return UsersRepository.getAllUsers().stream()
                .filter(u -> u.nbDaysBeforeBirthday == inNbDays)
                .collect(Collectors.toSet());
    }

    public static boolean associationExists(User first, User second) {
        Long c = jdbc.queryForObject("""
                SELECT COUNT(*) FROM USER_RELATIONS
                 WHERE first_user = :a AND second_user = :b
                """, Map.of("a", first.id, "b", second.id), Long.class);
        return c != null && c > 0;
    }

    public static void addAssociation(User userThatSendTheRequest, User userThatReceiveTheRequest) {
        LocalDateTime now = LocalDateTime.now();
        JdbcUtil.doInTransaction(() -> {
            jdbc.update("""
                    INSERT INTO USER_RELATIONS (first_user, second_user, relation_date)
                    VALUES (:a, :b, :d)
                    """, new MapSqlParameterSource()
                    .addValue("a", userThatSendTheRequest.id)
                    .addValue("b", userThatReceiveTheRequest.id)
                    .addValue("d", now));
            jdbc.update("""
                    INSERT INTO USER_RELATIONS (first_user, second_user, relation_date)
                    VALUES (:a, :b, :d)
                    """, new MapSqlParameterSource()
                    .addValue("a", userThatReceiveTheRequest.id)
                    .addValue("b", userThatSendTheRequest.id)
                    .addValue("d", now));
        });
    }

    public static void deleteAssociation(User firstUser, User secondUser) {
        jdbc.update("""
                DELETE FROM USER_RELATIONS
                 WHERE (first_user = :a AND second_user = :b)
                    OR (first_user = :b AND second_user = :a)
                """, Map.of("a", firstUser.id, "b", secondUser.id));
    }

    public static Set<User> getAllUsersInRelation(User user) {
        return getAllUsersInRelation(user, StringUtils.EMPTY, -1, -1);
    }

    public static Set<User> getAllUsersInRelation(User user, String nameOrEmail, int firstRow, int limit) {
        boolean filter = !StringUtils.isBlank(nameOrEmail);
        StringBuilder sql = new StringBuilder("""
                SELECT %s
                  FROM USER_RELATIONS r
                  INNER JOIN USERS u ON u.id = r.first_user
                 WHERE r.second_user = :id
                """.formatted(USER_COLS));
        MapSqlParameterSource params = new MapSqlParameterSource("id", user.id);
        if (filter) {
            sql.append("""
                 AND (LOWER(u.name) LIKE :q ESCAPE '!' OR LOWER(u.email) LIKE :q ESCAPE '!')
                """);
            params.addValue("q", JdbcUtil.sanitizeSQLLike(nameOrEmail));
        }
        sql.append(" ORDER BY u.name, u.email, u.id ");
        if (limit > 0) {
            sql.append(" LIMIT :limit OFFSET :offset ");
            params.addValue("limit", limit);
            params.addValue("offset", Math.max(firstRow, 0));
        }
        return new LinkedHashSet<>(jdbc.query(sql.toString(), params, (rs, i) -> mapUser(rs)));
    }

    public static int getAllUsersInRelationCount(User user, String nameOrEmail) {
        boolean filter = !StringUtils.isBlank(nameOrEmail);
        StringBuilder sql = new StringBuilder("""
                SELECT COUNT(*)
                  FROM USER_RELATIONS r
                  INNER JOIN USERS u ON u.id = r.first_user
                 WHERE r.second_user = :id
                """);
        MapSqlParameterSource params = new MapSqlParameterSource("id", user.id);
        if (filter) {
            sql.append("""
                 AND (LOWER(u.name) LIKE :q ESCAPE '!' OR LOWER(u.email) LIKE :q ESCAPE '!')
                """);
            params.addValue("q", JdbcUtil.sanitizeSQLLike(nameOrEmail));
        }
        Long c = jdbc.queryForObject(sql.toString(), params, Long.class);
        return c == null ? 0 : c.intValue();
    }

    /**
     * Recherche avec 0 / 1 / 2 erreurs de frappe (comme l'ancien HQL).
     */
    public static Set<User> getAllUsersInRelationWithPossibleTypo(User user,
                                                                  String userNameOrEmail,
                                                                  int firstRow,
                                                                  int limit) {
        final String sanitizedToken = JdbcUtil.sanitizeSQLLike(userNameOrEmail);
        int length = sanitizedToken.length() - StringUtils.countMatches(sanitizedToken, "!") - 2;

        // match exact
        Set<User> result = new LinkedHashSet<>(getAllUsersInRelation(user, userNameOrEmail, firstRow, limit));

        // 1 erreur
        if (length > 0) {
            result.addAll(queryWithTypos(user, sanitizedToken, 1, firstRow, limit));
        }
        // 2 erreurs
        if (length > 1) {
            result.addAll(queryWithTypos(user, sanitizedToken, 2, firstRow, limit));
        }
        return result;
    }

    private static List<User> queryWithTypos(User user, String sanitizedToken, int nbErrors, int firstRow, int limit) {
        List<String> patterns = new ArrayList<>();
        if (nbErrors == 1) {
            for (int i = 1; i < sanitizedToken.length() - 1; i++) {
                if (sanitizedToken.charAt(i) == '!') continue;
                patterns.add(sanitizedToken.substring(0, i) + "_" + sanitizedToken.substring(i + 1));
            }
        } else {
            for (int i = 1; i < sanitizedToken.length() - 2; i++) {
                if (sanitizedToken.charAt(i) == '!' || sanitizedToken.charAt(i + 1) == '!') continue;
                patterns.add(sanitizedToken.substring(0, i) + "__" + sanitizedToken.substring(i + 2));
            }
        }
        if (patterns.isEmpty()) return List.of();

        StringBuilder sql = new StringBuilder("""
                SELECT DISTINCT %s
                  FROM USER_RELATIONS r
                  INNER JOIN USERS u ON u.id = r.first_user
                 WHERE r.second_user = :id AND (
                """.formatted(USER_COLS));
        MapSqlParameterSource params = new MapSqlParameterSource("id", user.id);
        for (int i = 0; i < patterns.size(); i++) {
            if (i > 0) sql.append(" OR ");
            String pName = "p" + i;
            String pEmail = "e" + i;
            sql.append("(LOWER(u.name) LIKE :").append(pName).append(" ESCAPE '!'")
                    .append(" OR LOWER(u.email) LIKE :").append(pEmail).append(" ESCAPE '!')");
            params.addValue(pName, patterns.get(i));
            params.addValue(pEmail, patterns.get(i));
        }
        sql.append(") ORDER BY u.name, u.email, u.id ");
        if (limit > 0) {
            sql.append(" LIMIT :limit OFFSET :offset ");
            params.addValue("limit", limit);
            params.addValue("offset", Math.max(firstRow, 0));
        }
        return jdbc.query(sql.toString(), params, (rs, i) -> mapUser(rs));
    }

    /**
     * @return All users matching the name/email that are in suggestedBy network,
     *         but not in suggestedTo network.
     */
    public static Set<User> getAllUsersInRelationNotInOtherNetwork(User suggestedBy,
                                                                   User suggestedTo,
                                                                   String userNameOrEmail,
                                                                   int firstRow,
                                                                   int limit) {
        logger.debug(suggestedBy + " / " + suggestedTo + " / " + userNameOrEmail);

        final String theUserNameOrEmail = JdbcUtil.sanitizeSQLLike(userNameOrEmail);

        // HQL d'origine :
        //   u.id = r.second AND r.first = :suggestedBy
        //   NOT EXISTS amis de suggestedTo avec le même second
        String sql = """
            SELECT %s
              FROM USER_RELATIONS r
              INNER JOIN USERS u ON u.id = r.second_user
             WHERE r.first_user = :suggestedBy
               AND (LOWER(u.name) LIKE :q ESCAPE '!' OR LOWER(u.email) LIKE :q ESCAPE '!')
               AND NOT EXISTS (
                     SELECT 1
                       FROM USER_RELATIONS r2
                       INNER JOIN USERS u2 ON u2.id = r2.second_user
                      WHERE r2.first_user = :suggestedTo
                        AND (LOWER(u2.name) LIKE :q ESCAPE '!' OR LOWER(u2.email) LIKE :q ESCAPE '!')
                        AND r.second_user = r2.second_user
                   )
             ORDER BY u.name, u.email, u.id
             LIMIT :limit OFFSET :offset
            """.formatted(USER_COLS);

        return new HashSet<>(jdbc.query(sql,
                new MapSqlParameterSource()
                        .addValue("suggestedBy", suggestedBy.id)
                        .addValue("suggestedTo", suggestedTo.id)
                        .addValue("q", theUserNameOrEmail)
                        .addValue("limit", limit)
                        .addValue("offset", firstRow),
                (rs, i) -> mapUser(rs)));
    }
}