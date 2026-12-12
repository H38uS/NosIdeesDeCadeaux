package com.mosioj.ideescadeaux.core.model.repositories.booking;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.model.entities.text.SousReservation;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class SousReservationRepository {

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private SousReservationRepository() {
    }

    public static void remove(Idee idee) {
        jdbc.update("DELETE FROM SOUS_RESERVATION WHERE idee_id = :id", Map.of("id", idee.getId()));
    }

    public static void remove(Integer id) {
        jdbc.update("DELETE FROM SOUS_RESERVATION WHERE id = :id", Map.of("id", id));
    }

    public static void sousReserver(Idee idea, User user, String comment) {
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("""
                        INSERT INTO SOUS_RESERVATION (idee_id, user_id, text, date_reservation)
                        VALUES (:idee, :user, :text, :date)
                        """,
                new MapSqlParameterSource()
                        .addValue("idee", idea.getId())
                        .addValue("user", user.id)
                        .addValue("text", comment)
                        .addValue("date", now));
    }

    /**
     * JOIN USERS — colonnes : idee_id, user_id, date_reservation, text
     */
    public static List<SousReservation> getSousReservations(Idee idea) {
        return jdbc.query("""
                        SELECT s.id, s.text, s.date_reservation,
                               u.id AS u_id, u.email AS u_email, u.name AS u_name, u.avatar AS u_avatar
                          FROM SOUS_RESERVATION s
                          INNER JOIN USERS u ON u.id = s.user_id
                         WHERE s.idee_id = :idee
                         ORDER BY s.date_reservation
                        """,
                Map.of("idee", idea.getId()),
                (rs, i) -> {

                    User u = new User();
                    u.id = rs.getInt("u_id");
                    u.email = rs.getString("u_email");
                    u.name = rs.getString("u_name");
                    u.avatar = rs.getString("u_avatar");
                    u.postLoad();

                    SousReservation s = new SousReservation(idea, u, rs.getObject("date_reservation", LocalDateTime.class));
                    s.id = rs.getInt("id");
                    s.setText(rs.getString("text"));
                    return s;
                });
    }
}