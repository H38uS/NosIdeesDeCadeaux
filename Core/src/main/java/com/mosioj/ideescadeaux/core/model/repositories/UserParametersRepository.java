package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.UserParameter;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Table USER_PARAMETERS
 * Colonnes : id, user_id, parameter_name, parameter_value
 */
public class UserParametersRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private UserParametersRepository() {}

    private static UserParameter map(java.sql.ResultSet rs, User user) throws java.sql.SQLException {
        UserParameter p = new UserParameter();
        p.id = rs.getInt("id");
        p.user = user;
        p.parameterName = rs.getString("parameter_name");
        p.parameterValue = rs.getString("parameter_value");
        return p;
    }

    public static List<UserParameter> getParameters(User user) {
        return jdbc.query("""
                SELECT id, parameter_name, parameter_value
                  FROM USER_PARAMETERS
                 WHERE user_id = :uid
                """, Map.of("uid", user.id), (rs, i) -> map(rs, user));
    }

    public static Optional<UserParameter> getParameter(User user, String parameterName) {
        return jdbc.query("""
                SELECT id, parameter_name, parameter_value
                  FROM USER_PARAMETERS
                 WHERE user_id = :uid AND parameter_name = :name
                """, Map.of("uid", user.id, "name", parameterName),
                (rs, i) -> map(rs, user)).stream().findFirst();
    }

    public static void insert(User user, String parameterName, String parameterValue) {
        jdbc.update("""
                INSERT INTO USER_PARAMETERS (user_id, parameter_name, parameter_value)
                VALUES (:uid, :name, :val)
                """,
                new MapSqlParameterSource()
                        .addValue("uid", user.id)
                        .addValue("name", parameterName)
                        .addValue("val", parameterValue));
    }

    public static void update(UserParameter parameter) {
        jdbc.update("""
                UPDATE USER_PARAMETERS
                   SET parameter_value = :val
                 WHERE id = :id
                """, Map.of("val", parameter.parameterValue, "id", parameter.id));
    }

    public static void insertUpdateParameter(User user, String paramName, String paramValue) {
        Optional<UserParameter> parameter = getParameter(user, paramName);
        if (parameter.isPresent()) {
            UserParameter p = parameter.get();
            p.parameterValue = paramValue;
            update(p);
        } else {
            insert(user, paramName, paramValue);
        }
    }

    public static void deleteAllUserParameters(int userId) {
        jdbc.update("DELETE FROM USER_PARAMETERS WHERE user_id = :id", Map.of("id", userId));
    }
}