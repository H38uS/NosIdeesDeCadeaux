package com.mosioj.ideescadeaux.core.model.repositories.booking;

import com.mosioj.ideescadeaux.core.model.entities.IdeaGroup;
import com.mosioj.ideescadeaux.core.model.entities.IdeaGroupContent;
import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.repositories.IdeesRepository;
import com.mosioj.ideescadeaux.core.model.repositories.NotificationsRepository;
import com.mosioj.ideescadeaux.core.model.repositories.UserRelationsRepository;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.util.*;
import java.util.stream.Collectors;

public class GroupIdeaRepository {

    private static final Logger logger = LogManager.getLogger(GroupIdeaRepository.class);
    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private GroupIdeaRepository() {
    }

    private static IdeaGroup mapGroup(java.sql.ResultSet rs) throws java.sql.SQLException {
        IdeaGroup g = new IdeaGroup(rs.getInt("id"), rs.getDouble("needed_price"));
        g.setShares(GroupIdeaContentRepository.getContentOf(g));
        return g;
    }

    public static Optional<IdeaGroup> getGroup(int id) {
        return getGroupDetails(id);
    }

    public static Optional<IdeaGroup> getGroupDetails(Integer groupId) {
        if (groupId == null) return Optional.empty();
        List<IdeaGroup> list = jdbc.query(
                "SELECT id, needed_price FROM GROUP_IDEA WHERE id = :id",
                Map.of("id", groupId),
                (rs, i) -> mapGroup(rs));
        return list.stream().findFirst();
    }

    /**
     * Crée un groupe avec total (needed_price) et une première participation.
     */
    public static IdeaGroup createAGroup(double total, double amount, User user) {
        return JdbcUtil.doInTransaction(j -> {
            GeneratedKeyHolder kh = new GeneratedKeyHolder();
            j.update("""
                            INSERT INTO GROUP_IDEA (needed_price) VALUES (:total)
                            """,
                    new MapSqlParameterSource("total", total),
                    kh, new String[]{"id"});
            IdeaGroup group = new IdeaGroup(Objects.requireNonNull(kh.getKey()).intValue(), total);
            GroupIdeaContentRepository.addNewAmount(group, user, amount);
            return group;
        });
    }

    public static void deleteGroup(IdeaGroup group) {
        if (group == null) return;
        NotificationsRepository.terminator().whereGroupIdea(group).terminates();
        JdbcUtil.doInTransaction(() -> {
            GroupIdeaContentRepository.removeParticipationTo(group);
            jdbc.update("DELETE FROM GROUP_IDEA WHERE id = :id", Map.of("id", group.id));
        });
    }

    public static void deleteEmptyGroups() {
        jdbc.update("""
                DELETE FROM GROUP_IDEA
                 WHERE id NOT IN (SELECT group_id FROM GROUP_IDEA_CONTENT)
                """, Map.of());
    }

    public static boolean removeUserFromGroup(User user, IdeaGroup group) {
        GroupIdeaContentRepository.removeParticipationOfTo(group, user);
        boolean isEmpty = getGroupDetails(group.id)
                .map(IdeaGroup::getShares)
                .map(Set::isEmpty)
                .orElse(true);
        if (isEmpty) {
            deleteGroup(group);
        }
        return !isEmpty;
    }

    public static List<User> getPotentialGroupUser(IdeaGroup group, User connectedUser) {
        Optional<User> ideaOwner = IdeesRepository.getIdeaOwnerFromGroup(group);
        if (ideaOwner.isEmpty()) {
            logger.error("No idea or idea owner corresponding to group {}...", group.id);
            return Collections.emptyList();
        }
        Set<User> ideaOwnerFriends = UserRelationsRepository.getAllUsersInRelation(ideaOwner.get());
        Set<User> myFriends = UserRelationsRepository.getAllUsersInRelation(connectedUser);
        List<User> groupMember = group.getShares().stream().map(IdeaGroupContent::getUser).toList();
        return ideaOwnerFriends.stream()
                .filter(myFriends::contains)
                .filter(u -> !groupMember.contains(u))
                .collect(Collectors.toList());
    }
}