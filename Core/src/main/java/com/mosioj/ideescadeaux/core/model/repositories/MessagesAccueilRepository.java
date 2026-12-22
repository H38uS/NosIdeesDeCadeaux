package com.mosioj.ideescadeaux.core.model.repositories;

import com.mosioj.ideescadeaux.core.model.repositories.columns.MessagesAccueilColumns;
import com.mosioj.ideescadeaux.core.utils.db.JdbcUtil;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.*;
import java.util.stream.Collectors;

public class MessagesAccueilRepository {

    private static final String TABLE_NAME = "MESSAGES_ACCUEIL";
    private static final NamedParameterJdbcTemplate jdbc = JdbcUtil.getJdbc();

    private static Map<String, List<String>> messages;

    private MessagesAccueilRepository() {}

    private Map<String, List<String>> getThem() {
        String sql = "SELECT " + MessagesAccueilColumns.TYPE + ", " + MessagesAccueilColumns.TEXT
                + " FROM " + TABLE_NAME;
        List<Map<String, Object>> rows = jdbc.getJdbcTemplate().queryForList(sql);
        return rows.stream().collect(Collectors.groupingBy(
                r -> String.valueOf(r.get(MessagesAccueilColumns.TYPE.name())),
                Collectors.mapping(r -> String.valueOf(r.get(MessagesAccueilColumns.TEXT.name())), Collectors.toList())
        ));
    }

    public static Map<String, List<String>> getMessages() {
        if (messages == null) {
            messages = new MessagesAccueilRepository().getThem();
        }
        return messages;
    }

    public static Optional<List<String>> getMessagesOf(String type) {
        return Optional.ofNullable(getMessages().get(type));
    }

    public static String getOneChristmasMessage() {
        List<String> possibilities = getMessagesOf(MessageTypes.NOEL.name()).orElseGet(ArrayList::new);
        if (possibilities.isEmpty()) return "Noël arrive bientôt...";
        return possibilities.get(new Random().nextInt(possibilities.size()));
    }

    public static String getOneBirthdayMessage() {
        List<String> possibilities = getMessagesOf(MessageTypes.BIRTHDAY.name()).orElseGet(ArrayList::new);
        if (possibilities.isEmpty()) return "Des anniversaires arrivent bientôt...";
        return possibilities.get(new Random().nextInt(possibilities.size()));
    }

    public static String getOneNothingMessage() {
        List<String> possibilities = getMessagesOf(MessageTypes.NOTHING.name()).orElseGet(ArrayList::new);
        if (possibilities.isEmpty()) {
            return "Aucun anniversaire dans peu de temps... C'est le bon moment pour récupérer des repas !";
        }
        return possibilities.get(new Random().nextInt(possibilities.size()));
    }

    private enum MessageTypes { NOEL, BIRTHDAY, NOTHING }
}