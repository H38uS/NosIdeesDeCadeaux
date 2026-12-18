package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.entities.BookingInformation;
import com.mosioj.ideescadeaux.core.model.entities.IdeaGroup;
import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.UserParameter;
import com.mosioj.ideescadeaux.core.model.entities.notifications.NType;
import com.mosioj.ideescadeaux.core.model.entities.notifications.Notification;
import com.mosioj.ideescadeaux.core.model.entities.notifications.NotificationActivation;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.model.repositories.booking.GroupIdeaContentRepository;
import com.mosioj.ideescadeaux.core.utils.EmailSender;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;

public class NotificationsRepository {

    private static final Logger logger = LogManager.getLogger(NotificationsRepository.class);

    public static final String NOTIF_TYPE_ADMIN_ERROR = "ADMIN_ERROR";
    public static final String NOTIF_TYPE_NEW_INSCRIPTION = "NEW_INSCRIPTION";

    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();
    private static final Properties notificationProperties = new Properties();

    private NotificationsRepository() {}

    // -------------------------------------------------------------------------
    // SELECT avec jointures (1 requête, pas de getUser/getIdea par notif)
    // -------------------------------------------------------------------------

    private static final String SELECT_NOTIFICATION = """
            SELECT
              n.id, n.type, n.is_unread, n.read_on, n.creation_date,
              n.owner, n.user_id_param, n.idea_id_param, n.group_id_param,

              o.id AS o_id, o.name AS o_name, o.email AS o_email, o.avatar AS o_avatar,
              o.birthday AS o_birthday,

              up.id AS up_id, up.name AS up_name, up.email AS up_email, up.avatar AS up_avatar,
              up.birthday AS up_birthday,

              i.id AS i_id, i.text AS i_text, i.status AS i_status,
              io.id AS io_id, io.name AS io_name, io.email AS io_email, io.avatar AS io_avatar,

              g.id AS g_id, g.needed_price AS g_needed_price
            FROM NOTIFICATIONS n
            LEFT JOIN USERS o ON o.id = n.owner
            LEFT JOIN USERS up ON up.id = n.user_id_param
            LEFT JOIN IDEES i ON i.id = n.idea_id_param
            LEFT JOIN USERS io ON io.id = i.owner
            LEFT JOIN GROUP_IDEA g ON g.id = n.group_id_param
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

    private static User mapUserNoBirthday(ResultSet rs) throws SQLException {
        Integer id = rs.getObject("io_" + "id", Integer.class);
        if (id == null) {
            return null;
        }
        return new User(
                id,
                rs.getString("io_" + "name"),
                rs.getString("io_" + "email"),
                rs.getString("io_" + "avatar")
        );
    }

    private static Notification mapNotification(ResultSet rs) throws SQLException {
        Notification n = new Notification(NType.valueOf(rs.getString("type")));
        n.setId(rs.getInt("id"));
        n.isUnread = rs.getString("is_unread");
        n.readOn = rs.getObject("read_on", LocalDateTime.class);
        // creationTime private : set via reflection-free path if setter exists
        setCreationTime(n, rs.getObject("creation_date", LocalDateTime.class));

        n.setOwner(mapUser(rs, "o_"));

        User userParam = mapUser(rs, "up_");
        if (userParam != null) {
            n.setUserParameter(userParam);
        }

        Integer ideaId = rs.getObject("i_id", Integer.class);
        if (ideaId != null) {
            Idee idea = new Idee(BookingInformation.noBooking());
            idea.id = ideaId;
            idea.setText(rs.getString("i_text"));
            idea.setStatus(rs.getString("i_status"));
            idea.owner = mapUserNoBirthday(rs);
            n.setIdeaParameter(idea);
        }

        Integer groupId = rs.getObject("g_id", Integer.class);
        if (groupId != null) {
            n.setGroupParameter(new IdeaGroup(groupId, rs.getDouble("g_needed_price")));
        }

        return n;
    }

    private static void setCreationTime(Notification n, LocalDateTime creationTime) {
        if (creationTime == null) {
            return;
        }
        try {
            var f = Notification.class.getDeclaredField("creationTime");
            f.setAccessible(true);
            f.set(n, creationTime);
        } catch (ReflectiveOperationException ignored) {
            // si tu exposes setCreationTime / champ public, préférer ça
        }
    }

    private static List<Notification> queryNotifications(String whereAndOrder, MapSqlParameterSource params) {
        List<Notification> list = jdbc.query(
                SELECT_NOTIFICATION + whereAndOrder,
                params,
                (rs, i) -> mapNotification(rs));
        attachGroupShares(list);
        return list;
    }

    private static void attachGroupShares(List<Notification> notifications) {
        Map<Integer, IdeaGroup> groups = new LinkedHashMap<>();
        for (Notification n : notifications) {
            n.getGroupParameter().ifPresent(g -> groups.putIfAbsent(g.id, g));
        }
        for (IdeaGroup group : groups.values()) {
            group.setShares(GroupIdeaContentRepository.getContentOf(group));
        }
    }

    // -------------------------------------------------------------------------
    // Email + activation SITE / EMAIL / EMAIL_SITE / NONE
    // -------------------------------------------------------------------------

    public static void sendEmail(Notification notification) {
        final String start = "<a href=\"" + notificationProperties.get("urlTillProtectedPublic");
        String text = notification.getText()
                .replaceAll("<a href=\"protected/", start + "protected/")
                .replaceAll("<a href=\"public/", start + "public/");
        String body = notificationProperties.get("mail_template").toString()
                .replaceAll("\\$\\$text\\$\\$", text);
        EmailSender.sendEmail(
                notification.getOwner().getEmail(),
                "Nos idées de cadeaux - Nouvelle notification !",
                body);
    }

    /**
     * Sauvegarde (site) et/ou envoie (email) selon la préférence utilisateur.
     * Préférence : USER_PARAMETERS.parameter_name = NType.name(),
     *              parameter_value = NotificationActivation (défaut EMAIL_SITE).
     */
    public static Notification add(Notification notification) {
        logger.info("Creating notification {} for user {}. Parameters: user={}, idea={}, group={}.",
                notification.getType(),
                notification.getOwner(),
                notification.getUserParameter(),
                notification.getIdeaParameter(),
                notification.getGroupParameter());
        try {
            NotificationActivation activation =
                    getActivationType(notification.getOwner(), notification);

            if (activation == NotificationActivation.SITE
                    || activation == NotificationActivation.EMAIL_SITE) {
                persist(notification);
            }

            if (activation == NotificationActivation.EMAIL
                    || activation == NotificationActivation.EMAIL_SITE) {
                sendEmail(notification);
            }
        } catch (Exception e) {
            logger.warn("Exception while trying to add a notification.", e);
        }
        return notification;
    }

    /**
     * Utilise parameter_value (EMAIL_SITE, SITE, …).
     * L’ancien code lisait parameter_name (bug → toujours défaut).
     */
    private static NotificationActivation getActivationType(User user, Notification notif) {
        try {
            final String value = UserParametersRepository
                    .getParameter(user, notif.getType().name())
                    .map(UserParameter::getParameterValue)
                    .orElse("EMAIL_SITE");
            return NotificationActivation.valueOf(value);
        } catch (IllegalArgumentException e) {
            return NotificationActivation.EMAIL_SITE;
        }
    }

    private static void persist(Notification n) {
        LocalDateTime now = LocalDateTime.now();
        if (n.isUnread == null) {
            n.isUnread = "N"; // comportement historique de l’entité
        }
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update("""
                INSERT INTO NOTIFICATIONS
                  (type, owner, user_id_param, idea_id_param, group_id_param, creation_date, is_unread)
                VALUES
                  (:type, :owner, :userParam, :ideaParam, :groupParam, :created, :unread)
                """,
                new MapSqlParameterSource()
                        .addValue("type", n.getType().name())
                        .addValue("owner", n.getOwner().id)
                        .addValue("userParam", n.getUserParameter().map(u -> u.id).orElse(null))
                        .addValue("ideaParam", n.getIdeaParameter().map(Idee::getId).orElse(null))
                        .addValue("groupParam", n.getGroupParameter().map(g -> g.id).orElse(null))
                        .addValue("created", now)
                        .addValue("unread", n.isUnread),
                kh, new String[]{"id"});
        if (kh.getKey() != null) {
            n.setId(kh.getKey().intValue());
        }
        setCreationTime(n, now);
    }

    // -------------------------------------------------------------------------
    // Drop
    // -------------------------------------------------------------------------

    public static void remove(Notification notification) {
        logger.info("Suppression de la notification {}", notification.id);
        terminator().whereId(notification.getId()).terminates();
    }

    public static NotificationTerminator terminator() {
        return new NotificationTerminator();
    }

    public static class NotificationTerminator {

        private final StringBuilder where = new StringBuilder(" WHERE 1 = 1 ");
        private final MapSqlParameterSource params = new MapSqlParameterSource();
        private int idx;

        private String next(String base) {
            idx++;
            return base + idx;
        }

        public NotificationTerminator whereId(int id) {
            String k = next("id");
            where.append(" AND id = :").append(k).append(" ");
            params.addValue(k, id);
            return this;
        }

        public NotificationTerminator whereOwner(User owner) {
            String k = next("owner");
            where.append(" AND owner = :").append(k).append(" ");
            params.addValue(k, owner.id);
            return this;
        }

        public NotificationTerminator whereType(NType... types) {
            if (types == null || types.length == 0) {
                return this;
            }
            List<String> names = Arrays.stream(types).map(Enum::name).toList();
            String k = next("types");
            where.append(" AND type IN (:").append(k).append(") ");
            params.addValue(k, names);
            return this;
        }

        public NotificationTerminator whereUser(User user) {
            String k = next("user");
            where.append(" AND user_id_param = :").append(k).append(" ");
            params.addValue(k, user.id);
            return this;
        }

        public NotificationTerminator whereIdea(Idee idea) {
            String k = next("idea");
            where.append(" AND idea_id_param = :").append(k).append(" ");
            params.addValue(k, idea.getId());
            return this;
        }

        public NotificationTerminator whereGroupIdea(IdeaGroup group) {
            String k = next("group");
            where.append(" AND group_id_param = :").append(k).append(" ");
            params.addValue(k, group.id);
            return this;
        }

        public void terminates() {
            int nb = jdbc.update("DELETE FROM NOTIFICATIONS " + where, params);
            logger.debug("{} notifications deleted using {} / {}", nb, where, params);
        }
    }

    // -------------------------------------------------------------------------
    // Fetcher
    // -------------------------------------------------------------------------

    public static int getUserNotificationCountWithChildren(User user) {
        Long c = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                  SELECT 1 FROM NOTIFICATIONS WHERE owner = :owner
                  UNION ALL
                  SELECT 1
                    FROM NOTIFICATIONS n
                    INNER JOIN PARENT_RELATIONSHIP p ON n.owner = p.child_id
                   WHERE p.parent_id = :owner
                ) c
                """, Map.of("owner", user.id), Long.class);
        return c == null ? 0 : c.intValue();
    }

    public static NotificationFetcher fetcher() {
        return new NotificationFetcher();
    }

    public static class NotificationFetcher {

        private final StringBuilder whereClause = new StringBuilder(" WHERE 1 = 1 ");
        private final MapSqlParameterSource params = new MapSqlParameterSource();
        private int idx;

        private String next(String base) {
            idx++;
            return base + idx;
        }

        public NotificationFetcher whereId(int id) {
            String k = next("id");
            whereClause.append(" AND n.id = :").append(k).append(" ");
            params.addValue(k, id);
            return this;
        }

        public NotificationFetcher whereOwner(User owner) {
            String k = next("owner");
            whereClause.append(" AND n.owner = :").append(k).append(" ");
            params.addValue(k, owner.id);
            return this;
        }

        public NotificationFetcher whereType(NType type) {
            String k = next("type");
            whereClause.append(" AND n.type = :").append(k).append(" ");
            params.addValue(k, type.name());
            return this;
        }

        public NotificationFetcher whereUser(User user) {
            String k = next("user");
            whereClause.append(" AND n.user_id_param = :").append(k).append(" ");
            params.addValue(k, user.id);
            return this;
        }

        public NotificationFetcher whereIdea(Idee idea) {
            String k = next("idea");
            whereClause.append(" AND n.idea_id_param = :").append(k).append(" ");
            params.addValue(k, idea.getId());
            return this;
        }

        /** Signature historique : void (utilisable en method reference ifPresent). */
        public void whereGroupIdea(IdeaGroup group) {
            String k = next("group");
            whereClause.append(" AND n.group_id_param = :").append(k).append(" ");
            params.addValue(k, group.id);
        }

        public NotificationFetcher whereRead(boolean isRead) {
            String k = next("unread");
            // is_unread = 'N' → lue ; 'Y' → non lue
            whereClause.append(" AND n.is_unread = :").append(k).append(" ");
            params.addValue(k, isRead ? "N" : "Y");
            return this;
        }

        public boolean hasAny() {
            Long c = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM NOTIFICATIONS n " + whereClause,
                    params,
                    Long.class);
            return c != null && c > 0;
        }

        public Set<Notification> fetch() {
            final String fullQuery = SELECT_NOTIFICATION + whereClause
                    + " ORDER BY n.creation_date DESC, n.id DESC";
            logger.trace("[Perf] fetch. Query: {}. Parameters: {}", fullQuery, params);
            List<Notification> notifications = queryNotifications(
                    whereClause + " ORDER BY n.creation_date DESC, n.id DESC",
                    params);
            logger.trace("[Perf] Execution completed! Building the result...");
            return new LinkedHashSet<>(notifications);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers de lecture
    // -------------------------------------------------------------------------

    public static Set<Notification> findNotificationsMatching(Notification notification) {
        NotificationFetcher fetcher = fetcher()
                .whereOwner(notification.getOwner())
                .whereType(notification.getType());
        notification.getUserParameter().ifPresent(fetcher::whereUser);
        notification.getIdeaParameter().ifPresent(fetcher::whereIdea);
        notification.getGroupParameter().ifPresent(fetcher::whereGroupIdea);
        return fetcher.fetch();
    }

    public static Set<Notification> getUserNotifications(User owner, NType type) {
        return fetcher().whereOwner(owner).whereType(type).fetch();
    }

    public static Set<Notification> getUserReadNotifications(User user) {
        return fetcher().whereOwner(user).whereRead(true).fetch();
    }

    public static Set<Notification> getUserUnReadNotifications(User user) {
        return fetcher().whereOwner(user).whereRead(false).fetch();
    }

    public static Optional<Notification> getNotification(int notificationId) {
        return fetcher().whereId(notificationId).fetch().stream().findFirst();
    }

    // -------------------------------------------------------------------------
    // Admin
    // -------------------------------------------------------------------------

    private static void sendAdminNotification(String type, String message) {
        logger.info("Envoie d'une notification admin de type {}...", type);
        Object template = notificationProperties.get("mail_template");
        if (template == null) {
            logger.error("mail_template missing in notif.properties");
            return;
        }
        String body = template.toString()
                .replaceAll("\\$\\$text\\$\\$", Matcher.quoteReplacement(message));
        UsersRepository.getAllAdmins().stream()
                .map(User::getEmail)
                .forEach(email -> EmailSender.sendEmail(
                        email,
                        "Nos idées de cadeaux - Admin notification...",
                        body));
    }

    public static void notifyAboutANewInscription(String message) {
        logger.info("New person notification ! Message: {}", message);
        sendAdminNotification(NOTIF_TYPE_NEW_INSCRIPTION, message);
    }

    public static void notifyAboutAnError(String message) {
        sendAdminNotification(NOTIF_TYPE_ADMIN_ERROR, message);
    }

    public static void logError(User thisOne, Exception exception) {
        StringBuilder notifText = new StringBuilder();
        notifText.append("L'erreur suivante est survenue: ")
                .append(exception.getMessage()).append("<br/>");
        if (thisOne != null) {
            notifText.append("Email de l'utilisateur connecté: ")
                    .append(thisOne.getEmail()).append("<br/>");
        } else {
            notifText.append("Aucun utilisateur connecté.<br/>");
        }
        notifText.append("Stacktrace:<br/><br/>");
        for (StackTraceElement line : exception.getStackTrace()) {
            notifText.append(line).append("<br/>");
        }
        notifyAboutAnError(notifText.toString());
    }

    // -------------------------------------------------------------------------
    // Read / Unread
    // -------------------------------------------------------------------------

    public static void setRead(Notification notif) {
        notif.isUnread = "N";
        notif.readOn = LocalDateTime.now();
        jdbc.update("""
                UPDATE NOTIFICATIONS SET is_unread = 'N', read_on = :readOn WHERE id = :id
                """, Map.of("readOn", notif.readOn, "id", notif.id));
    }

    public static void setUnread(Notification notif) {
        notif.isUnread = "Y";
        jdbc.update("""
                UPDATE NOTIFICATIONS SET is_unread = 'Y', read_on = NULL WHERE id = :id
                """, Map.of("id", notif.id));
        notif.readOn = null;
    }

    static {
        InputStream input = NotificationsRepository.class.getResourceAsStream("/notif.properties");
        try {
            if (input == null) {
                logger.error("Cannot find the notif.properties resources...");
            } else {
                notificationProperties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            logger.warn(e);
        }
    }
}