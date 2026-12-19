package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.*;
import com.mosioj.ideescadeaux.core.model.entities.text.Comment;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.model.entities.text.Question;
import com.mosioj.ideescadeaux.core.model.entities.text.SousReservation;
import com.mosioj.ideescadeaux.core.model.repositories.booking.GroupIdeaContentRepository;
import com.mosioj.ideescadeaux.core.model.repositories.booking.GroupIdeaRepository;
import com.mosioj.ideescadeaux.core.model.repositories.booking.SousReservationRepository;
import com.mosioj.ideescadeaux.core.utils.date.MyDateFormatViewer;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

public class IdeesRepository {

    private static final Logger logger = LogManager.getLogger(IdeesRepository.class);
    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private IdeesRepository() {
    }

    /**
     * Jointures : owner / reserve / surprise / cree_par / priorite / categorie / groupe.
     * Une ligne = une idée (pas de join 1-N ici pour éviter les produits cartésiens).
     */
    private static final String SELECT_IDEA = """
            SELECT
              i.id, i.text, i.image, i.status,
              i.a_sous_reservation, i.reserve_le, i.modification_date, i.cree_le,
              i.owner, i.reserve, i.surprise_par, i.cree_par, i.priorite, i.type, i.groupe_kdo_id,
            
              o.id AS o_id, o.name AS o_name, o.email AS o_email, o.avatar AS o_avatar,
              o.birthday AS o_birthday,
            
              b.id AS b_id, b.name AS b_name, b.email AS b_email, b.avatar AS b_avatar,
              b.birthday AS b_birthday,
            
              s.id AS s_id, s.name AS s_name, s.email AS s_email, s.avatar AS s_avatar,
              s.birthday AS s_birthday,
            
              c.id AS c_id, c.name AS c_name, c.email AS c_email, c.avatar AS c_avatar,
              c.birthday AS c_birthday,
            
              p.id AS p_id, p.nom AS p_nom, p.ordre AS p_ordre, p.image AS p_image,
            
              cat.nom AS cat_nom, cat.image AS cat_image, cat.alt AS cat_alt, cat.type AS cat_type,
            
              g.id AS g_id, g.needed_price AS g_needed_price
            FROM IDEES i
            LEFT JOIN USERS o ON o.id = i.owner
            LEFT JOIN USERS b ON b.id = i.reserve
            LEFT JOIN USERS s ON s.id = i.surprise_par
            LEFT JOIN USERS c ON c.id = i.cree_par
            LEFT JOIN PRIORITES p ON p.id = i.priorite
            LEFT JOIN CATEGORIES cat ON cat.type = i.type
            LEFT JOIN GROUP_IDEA g ON g.id = i.groupe_kdo_id
            """;

    private static User mapUser(ResultSet rs, String prefix) throws SQLException {
        Integer id = rs.getObject(prefix + "id", Integer.class);
        if (id == null) {
            return null;
        }
        return new User(
                id,
                rs.getString(prefix + "name"),
                rs.getString(prefix + "email"),
                rs.getObject(prefix + "birthday", LocalDate.class),
                rs.getString(prefix + "avatar")
        );
    }

    private static Idee mapIdea(ResultSet rs) throws SQLException {
        User bookedBy = mapUser(rs, "b_");
        Integer groupId = rs.getObject("g_id", Integer.class);
        IdeaGroup group = null;
        if (groupId != null) {
            group = new IdeaGroup(groupId, rs.getDouble("g_needed_price"));
        }
        String isSubBooked = rs.getString("a_sous_reservation");
        LocalDateTime bookedOn = rs.getObject("reserve_le", LocalDateTime.class);

        BookingInformation booking = BookingInformation.fromAllPossibilities(
                bookedBy, group, isSubBooked, bookedOn);

        Idee idea = new Idee(booking);
        idea.id = rs.getInt("id");
        idea.setText(rs.getString("text"));
        idea.image = rs.getString("image");
        idea.setStatus(rs.getString("status"));
        idea.setLastModified(rs.getObject("modification_date", LocalDateTime.class));
        idea.createdOn = rs.getObject("cree_le", LocalDateTime.class);
        idea.setBookedOn(bookedOn);
        idea.bookingInformation = BookingInformation.fromAllPossibilities(bookedBy, group, isSubBooked, bookedOn);

        idea.owner = mapUser(rs, "o_");
        idea.surpriseBy = mapUser(rs, "s_");
        idea.createdBy = mapUser(rs, "c_");

        Integer prioId = rs.getObject("p_id", Integer.class);
        if (prioId != null) {
            Priority priority = new Priority();
            priority.id = prioId;
            priority.name = rs.getString("p_nom");
            priority.order = rs.getInt("p_ordre");
            priority.image = rs.getString("p_image");
            idea.priority = priority;
        }

        String catType = rs.getString("cat_type");
        if (catType != null) {
            idea.categorie = new Categorie(
                    rs.getString("cat_nom"),
                    rs.getString("cat_image"),
                    rs.getString("cat_alt"),
                    catType
            );
        }

        return idea;
    }

    /**
     * Charge idées + collections liées en peu de requêtes (pas de N+1).
     */
    private static List<Idee> queryIdeas(String whereAndOrder, MapSqlParameterSource params) {
        List<Idee> ideas = jdbc.query(SELECT_IDEA + whereAndOrder, params, (rs, i) -> mapIdea(rs));
        if (ideas.isEmpty()) {
            return ideas;
        }
        attachGroupShares(ideas);
        attachCollections(ideas);
        return ideas;
    }

    private static void attachGroupShares(List<Idee> ideas) {
        Map<Integer, IdeaGroup> groupsById = new LinkedHashMap<>();
        for (Idee idea : ideas) {
            idea.getBookingInformation()
                    .flatMap(BookingInformation::getBookingGroup)
                    .ifPresent(g -> groupsById.putIfAbsent(g.id, g));
        }
        if (groupsById.isEmpty()) {
            return;
        }
        // Une requête de contenus par groupe (déjà JOIN user dans GroupIdeaContentRepository)
        Map<Integer, Set<IdeaGroupContent>> all = GroupIdeaContentRepository.getContentOf(groupsById.keySet());
        groupsById.forEach((id, g) -> g.setShares(all.getOrDefault(id, Set.of())));
    }

    private static void attachCollections(List<Idee> ideas) {
        Map<Integer, Idee> byId = ideas.stream()
                .collect(Collectors.toMap(Idee::getId, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        List<Integer> ids = new ArrayList<>(byId.keySet());

        // Init vides
        byId.values().forEach(idea -> {
            idea.comments = new LinkedHashSet<>();
            idea.questions = new LinkedHashSet<>();
            idea.partialBooking = new LinkedHashSet<>();
            idea.upToDateRequest = new LinkedHashSet<>();
        });

        MapSqlParameterSource inIds = new MapSqlParameterSource("ids", ids);

        // Comments — JOIN written_by
        jdbc.query("""
                SELECT c.id, c.text, c.written_on, c.updatedAt, c.idea_id,
                       u.id AS u_id, u.name AS u_name, u.email AS u_email, u.avatar AS u_avatar
                  FROM COMMENTS c
                  INNER JOIN USERS u ON u.id = c.written_by
                 WHERE c.idea_id IN (:ids)
                 ORDER BY c.written_on
                """, inIds, rs -> {
            Idee idea = byId.get(rs.getInt("idea_id"));
            if (idea == null) return;
            Comment comment = new Comment();
            comment.id = rs.getInt("id");
            comment.setText(rs.getString("text"));
            comment.creationDate = rs.getObject("written_on", LocalDateTime.class);
            comment.updatedAt = rs.getObject("updatedAt", LocalDateTime.class);
            comment.lastEditedOn = MyDateFormatViewer.formatMine(
                    Optional.ofNullable(comment.updatedAt).orElse(comment.creationDate));
            comment.writtenBy = new User(
                    rs.getInt("u_id"), rs.getString("u_name"),
                    rs.getString("u_email"), rs.getString("u_avatar"));
            comment.idea = idea;
            idea.getComments().add(comment);
        });

        // Questions — JOIN written_by
        jdbc.query("""
                SELECT q.id, q.text, q.written_on, q.updatedAt, q.idea_id,
                       u.id AS u_id, u.name AS u_name, u.email AS u_email, u.avatar AS u_avatar
                  FROM QUESTIONS q
                  INNER JOIN USERS u ON u.id = q.written_by
                 WHERE q.idea_id IN (:ids)
                 ORDER BY q.written_on
                """, inIds, rs -> {
            Idee idea = byId.get(rs.getInt("idea_id"));
            if (idea == null) return;
            Question question = new Question(
                    rs.getInt("id"),
                    new User(
                            rs.getInt("u_id"), rs.getString("u_name"),
                            rs.getString("u_email"), rs.getString("u_avatar")),
                    idea,
                    rs.getObject("written_on", LocalDateTime.class)
            );
            question.setText(rs.getString("text"));
            idea.getQuestions().add(question);
        });

        // Sous-réservations — JOIN user (colonne idee_id)
        jdbc.query("""
                SELECT s.id, s.text, s.date_reservation, s.idee_id,
                       u.id AS u_id, u.name AS u_name, u.email AS u_email, u.avatar AS u_avatar
                  FROM SOUS_RESERVATION s
                  INNER JOIN USERS u ON u.id = s.user_id
                 WHERE s.idee_id IN (:ids)
                 ORDER BY s.date_reservation
                """, inIds, rs -> {
            Idee idea = byId.get(rs.getInt("idee_id"));
            if (idea == null) return;
            User user = new User(
                    rs.getInt("u_id"), rs.getString("u_name"),
                    rs.getString("u_email"), rs.getString("u_avatar"));
            SousReservation sous = new SousReservation(
                    idea, user, rs.getObject("date_reservation", LocalDateTime.class));
            sous.id = rs.getInt("id");
            sous.setText(rs.getString("text"));
            idea.partialBooking.add(sous);
        });

        // Is up to date — idee_id / user_id
        jdbc.query("""
                SELECT t.id, t.idee_id,
                       u.id AS u_id, u.name AS u_name, u.email AS u_email, u.avatar AS u_avatar
                  FROM IS_UP_TO_DATE t
                  INNER JOIN USERS u ON u.id = t.user_id
                 WHERE t.idee_id IN (:ids)
                """, inIds, rs -> {
            Idee idea = byId.get(rs.getInt("idee_id"));
            if (idea == null) return;
            // IsUpToDate : champs private → constructeur / factory si tu en as
            // Sinon expose un factory IsUpToDate.getIt(user, idea) déjà présent historiquement
            User askedBy = new User(
                    rs.getInt("u_id"), rs.getString("u_name"),
                    rs.getString("u_email"), rs.getString("u_avatar"));
            IsUpToDate req = IsUpToDate.getIt(askedBy);
            idea.getUpToDateRequest().add(req);
        });
    }

    /**
     * Idées soft-deleted d'un owner.
     */
    public static Set<Idee> getDeletedIdeasOf(User owner) {
        return new LinkedHashSet<>(queryIdeas("""
            WHERE i.owner = :owner
              AND COALESCE(i.status, 'THERE') = 'DELETED'
            ORDER BY i.modification_date DESC, i.id DESC
            """, new MapSqlParameterSource("owner", owner.id)));
    }

    /**
     * Idées non deleted où l'utilisateur a réservé / est dans un groupe / a sous-réservé.
     * DISTINCT via LinkedHashSet ; jointures 1-N seulement pour le filtre, pas dans le SELECT principal.
     */
    public static Set<Idee> getIdeasWhereIDoParticipateIn(User thisOne) {
        // 1) ids distincts (filtre booking)
        List<Integer> ids = jdbc.query("""
            SELECT DISTINCT i.id
              FROM IDEES i
              LEFT JOIN GROUP_IDEA_CONTENT gic ON gic.group_id = i.groupe_kdo_id
              LEFT JOIN SOUS_RESERVATION sr ON sr.idee_id = i.id
             WHERE COALESCE(i.status, 'THERE') <> 'DELETED'
               AND (
                    i.reserve = :uid
                 OR gic.user_id = :uid
                 OR sr.user_id = :uid
               )
            """,
                Map.of("uid", thisOne.id),
                (rs, row) -> rs.getInt("id"));

        if (ids.isEmpty()) {
            return Set.of();
        }

        // 2) chargement riche (même chemin que getIdea / getIdeasOf)
        return new LinkedHashSet<>(queryIdeas("""
            WHERE i.id IN (:ids)
              AND COALESCE(i.status, 'THERE') <> 'DELETED'
            ORDER BY p.ordre DESC, i.text, i.modification_date DESC, i.id DESC
            """, new MapSqlParameterSource("ids", ids)));
    }

    public static Set<Idee> getIdeasOf(User owner) {
        return new LinkedHashSet<>(queryIdeas("""
                WHERE i.owner = :owner AND COALESCE(i.status, 'THERE') <> 'DELETED'
                ORDER BY p.ordre DESC, i.text, i.modification_date DESC, i.id DESC
                """, new MapSqlParameterSource("owner", owner.id)));
    }

    public static Optional<Idee> getIdea(Integer idIdee) {
        if (idIdee == null) return Optional.empty();
        return queryIdeas("""
                WHERE i.id = :id AND COALESCE(i.status, 'THERE') <> 'DELETED'
                """, new MapSqlParameterSource("id", idIdee)).stream().findFirst();
    }

    public static Optional<Idee> getDeletedIdea(Integer idIdee) {
        if (idIdee == null) return Optional.empty();
        return queryIdeas("""
                WHERE i.id = :id AND COALESCE(i.status, 'THERE') = 'DELETED'
                """, new MapSqlParameterSource("id", idIdee)).stream().findFirst();
    }

    public static Optional<Idee> getIdeaFromGroup(IdeaGroup group) {
        if (group == null) return Optional.empty();
        return queryIdeas("""
                WHERE i.groupe_kdo_id = :gid AND COALESCE(i.status, 'THERE') <> 'DELETED'
                """, new MapSqlParameterSource("gid", group.id)).stream().findFirst();
    }

    public static Optional<User> getIdeaOwnerFromGroup(IdeaGroup group) {
        return getIdeaFromGroup(group).map(i -> i.owner);
    }

    // -------------------------------------------------------------------------
    // Booking → colonnes SQL (reserve, groupe_kdo_id, a_sous_reservation, reserve_le)
    // -------------------------------------------------------------------------

    private static MapSqlParameterSource bookingParams(Idee idea, LocalDateTime bookedOn) {
        BookingInformation bi = idea.getBookingInformation()
                .orElse(BookingInformation.noBooking());

        Integer reserveId = null;
        Integer groupId = null;
        String isSub = "N";
        LocalDateTime reserveLe = null;

        switch (bi.getBookingType()) {
            case SINGLE_PERSON -> {
                reserveId = bi.getBookingOwner().map(u -> u.id).orElse(null);
                reserveLe = bookedOn;
            }
            case GROUP -> {
                groupId = bi.getBookingGroup().map(g -> g.id).orElse(null);
                reserveLe = bookedOn;
            }
            case PARTIAL -> {
                isSub = "Y";
                reserveLe = bookedOn;
            }
            case NONE -> {
                // tout null / N
            }
        }

        return new MapSqlParameterSource()
                .addValue("reserve", reserveId)
                .addValue("groupe", groupId)
                .addValue("sous", isSub)
                .addValue("reserveLe", reserveLe);
    }

    private static MapSqlParameterSource coreParams(Idee idea) {
        return bookingParams(idea, null)
                .addValue("text", idea.getText())
                .addValue("owner", idea.owner != null ? idea.owner.id : null)
                .addValue("priorite", idea.priority != null ? idea.priority.id : null)
                .addValue("type", idea.categorie != null ? idea.categorie.getTitle() : null)
                .addValue("surprise", idea.surpriseBy != null ? idea.surpriseBy.id : null)
                .addValue("image", idea.image)
                .addValue("modif", idea.getLastModified())
                .addValue("creePar", idea.createdBy != null ? idea.createdBy.id : null)
                .addValue("creeLe", idea.createdOn)
                .addValue("status", idea.getStatus());
    }

    public static Idee saveTheIdea(Idee.IdeaBuilder builder) {
        Idee idea = builder.build();
        LocalDateTime now = LocalDateTime.now();
        if (idea.getLastModified() == null) {
            idea.setLastModified(now);
        }
        if (idea.createdOn == null) {
            idea.createdOn = now;
        }
        if (idea.getBookingInformation().isEmpty()) {
            idea.bookingInformation = BookingInformation.noBooking();
        }

        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO IDEES (
                  text, owner, reserve, groupe_kdo_id, priorite, type, surprise_par, image,
                  reserve_le, modification_date, a_sous_reservation, cree_par, cree_le, status
                ) VALUES (
                  :text, :owner, :reserve, :groupe, :priorite, :type, :surprise, :image,
                  :reserveLe, :modif, :sous, :creePar, :creeLe, :status
                )
                """, coreParams(idea), kh, new String[]{"id"});

        Number key = kh.getKey();
        if (key != null) {
            idea.id = key.intValue();
        }
        idea.comments = new LinkedHashSet<>();
        idea.questions = new LinkedHashSet<>();
        idea.partialBooking = new LinkedHashSet<>();
        idea.upToDateRequest = new LinkedHashSet<>();
        return idea;
    }

    public static boolean canBook(Idee idea, User user) {
        boolean notBooked = idea.getBookingInformation()
                .map(bi -> !bi.isBooked() || bi.isSubBooked())
                .orElse(true);
        return UserRelationsRepository.associationExists(idea.owner, user) && notBooked;
    }

    public static void trueRemove(Idee idea) {
        toutDereserver(idea);
        CommentsRepository.deleteAll(idea);
        JdbcUtil.doInTransaction(() -> {
            idea.getBookingInformation().flatMap(BookingInformation::getBookingGroup).ifPresent(group -> {
                GroupIdeaRepository.deleteGroup(group);
                NotificationsRepository.terminator().whereIdea(idea).terminates();
            });
            jdbc.update("DELETE FROM IDEES WHERE id = :id", Map.of("id", idea.id));
        });
    }

    public static boolean hasIdeas(User user) {
        Long c = jdbc.queryForObject(
                "SELECT COUNT(*) FROM IDEES WHERE owner = :id",
                Map.of("id", user.id), Long.class);
        return c != null && c > 0;
    }

    public static void touch(Idee idee) {
        idee.setLastModified(LocalDateTime.now());
        jdbc.update("""
                UPDATE IDEES SET modification_date = :modif WHERE id = :id
                """, Map.of("modif", idee.getLastModified(), "id", idee.id));
    }

    public static List<String> getAllImages() {
        return jdbc.query("""
                SELECT image FROM IDEES WHERE image IS NOT NULL AND image <> ''
                """, (rs, i) -> rs.getString(1));
    }

    /** Contenu métier uniquement — ne touche PAS reserve / groupe_kdo_id / a_sous_reservation / reserve_le. */
    public static void updateIdeaContent(Idee idea) {
        idea.setLastModified(LocalDateTime.now());
        jdbc.update("""
            UPDATE IDEES SET
              text = :text,
              owner = :owner,
              priorite = :priorite,
              type = :type,
              surprise_par = :surprise,
              image = :image,
              modification_date = :modif,
              status = :status
            WHERE id = :id
            """,
                new MapSqlParameterSource()
                        .addValue("text", idea.getText())
                        .addValue("owner", idea.owner != null ? idea.owner.id : null)
                        .addValue("priorite", idea.priority != null ? idea.priority.id : null)
                        .addValue("type", idea.categorie != null ? idea.categorie.getTitle() : null)
                        .addValue("surprise", idea.surpriseBy != null ? idea.surpriseBy.id : null)
                        .addValue("image", idea.image)
                        .addValue("modif", idea.getLastModified())
                        .addValue("status", idea.getStatus())
                        .addValue("id", idea.id));
    }

    /** Colonnes de réservation uniquement, date = idea.getBookedOn(). */
    public static void updateIdeaBooking(Idee idea) {
        idea.setLastModified(LocalDateTime.now());
        jdbc.update("""
            UPDATE IDEES SET
              reserve = :reserve,
              groupe_kdo_id = :groupe,
              a_sous_reservation = :sous,
              reserve_le = :reserveLe,
              modification_date = :modif
            WHERE id = :id
            """,
                bookingParams(idea, idea.getBookedOn())
                        .addValue("modif", idea.getLastModified())
                        .addValue("id", idea.id));
    }

    public static void reserver(Idee idea, User user) {
        LocalDateTime now = LocalDateTime.now();
        idea.setBookedOn(now);
        idea.bookingInformation = BookingInformation.fromASingleUser(user, now);
        updateIdeaBooking(idea);
    }

    public static void sousReserver(Idee idea) {
        LocalDateTime now = LocalDateTime.now();
        idea.setBookedOn(now);
        idea.bookingInformation = BookingInformation.fromAPartialReservation(now);
        updateIdeaBooking(idea);
    }

    public static void bookByGroup(Idee idea, IdeaGroup group) {
        LocalDateTime now = LocalDateTime.now();
        idea.setBookedOn(now);
        idea.bookingInformation = BookingInformation.fromAGroup(group, now);
        updateIdeaBooking(idea);
    }

    public static void dereserver(Idee idea, User user) {
        boolean isBooker = idea.getBookingInformation()
                .flatMap(BookingInformation::getBookingOwner)
                .map(user::equals)
                .orElse(false);
        if (isBooker) {
            idea.setBookedOn(null);
            idea.bookingInformation = BookingInformation.noBooking();
            updateIdeaBooking(idea);
        }
    }

    public static void toutDereserverSaufSousReservation(Idee idee) {
        idee.getBookingInformation().flatMap(BookingInformation::getBookingGroup).ifPresent(group -> {
            GroupIdeaContentRepository.removeParticipationTo(group);
            GroupIdeaRepository.deleteGroup(group);
        });
        boolean partial = idee.getBookingType() == BookingInformation.BookingType.PARTIAL;
        if (partial) {
            // garde PARTIAL + bookedOn existant
            idee.bookingInformation = BookingInformation.fromAPartialReservation(idee.getBookedOn());
        } else {
            idee.setBookedOn(null);
            idee.bookingInformation = BookingInformation.noBooking();
        }
        updateIdeaBooking(idee);
    }

    public static void toutDereserver(Idee idee) {
        SousReservationRepository.remove(idee);
        if (idee.partialBooking != null) {
            idee.partialBooking.clear();
        }
        idee.getBookingInformation().flatMap(BookingInformation::getBookingGroup).ifPresent(group -> {
            GroupIdeaContentRepository.removeParticipationTo(group);
            GroupIdeaRepository.deleteGroup(group);
        });
        idee.setBookedOn(null);
        idee.bookingInformation = BookingInformation.noBooking();
        updateIdeaBooking(idee);
    }

    public static void remove(Idee idea) throws java.sql.SQLException {
        logger.debug("Suppression de l'idée: {}", idea.id);
        if (idea.isASurprise()) {
            trueRemove(idea);
        } else {
            idea.setStatus("DELETED");
            updateIdeaContent(idea); // status seulement — réserve intacte si besoin historique
        }
    }

    public static void restoreIdea(Idee idea, boolean restoreBooking) {
        idea.setStatus(null);
        if (!restoreBooking) {
            toutDereserver(idea);
            updateIdeaContent(idea);
        } else {
            updateIdeaContent(idea);
        }
    }
}