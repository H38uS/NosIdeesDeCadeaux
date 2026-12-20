package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Table PARENT_RELATIONSHIP
 * Colonnes : id, parent_id, child_id, creation_date
 */
public class ParentRelationshipRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private ParentRelationshipRepository() {
    }

    public static void addParentRelationship(int parentId, int childId) {
        jdbc.update("""
                        INSERT INTO PARENT_RELATIONSHIP (parent_id, child_id, creation_date)
                        VALUES (:parent, :child, :created)
                        """,
                new MapSqlParameterSource()
                        .addValue("parent", parentId)
                        .addValue("child", childId)
                        .addValue("created", Timestamp.valueOf(LocalDateTime.now())));
    }

    public static void deleteAllRelationForUser(int userId) {
        jdbc.update("""
                DELETE FROM PARENT_RELATIONSHIP
                 WHERE parent_id = :id OR child_id = :id
                """, Map.of("id", userId));
    }

    public static void deleteParents(User child) {
        jdbc.update("""
                DELETE FROM PARENT_RELATIONSHIP
                 WHERE child_id = :id
                """, Map.of("id", child.id));
    }

    public static List<User> getChildren(User parent) {
        return jdbc.query("""
                SELECT u.id, u.email, u.name, u.avatar, u.password, u.birthday, u.last_login, u.creation_date, u.updatedAt
                  FROM PARENT_RELATIONSHIP p
                  INNER JOIN USERS u ON u.id = p.child_id
                 WHERE p.parent_id = :parent
                """, Map.of("parent", parent.id), UsersRepository.USER_MAPPER_LIGHT);
    }

    public static List<User> getParents(int childId) {
        return jdbc.query("""
                SELECT u.id, u.email, u.name, u.avatar, u.password, u.birthday, u.last_login, u.creation_date, u.updatedAt
                  FROM PARENT_RELATIONSHIP p
                  INNER JOIN USERS u ON u.id = p.parent_id
                 WHERE p.child_id = :child
                """, Map.of("child", childId), UsersRepository.USER_MAPPER_LIGHT);
    }

    public static boolean noRelationExists(int parentId, int childId) {
        Long c = jdbc.queryForObject("""
                SELECT COUNT(*) FROM PARENT_RELATIONSHIP
                 WHERE parent_id = :parent AND child_id = :child
                """, Map.of("parent", parentId, "child", childId), Long.class);
        return c != null && c == 0;
    }
}