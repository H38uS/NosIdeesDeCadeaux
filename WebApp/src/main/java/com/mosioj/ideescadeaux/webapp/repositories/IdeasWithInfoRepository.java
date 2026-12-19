package com.mosioj.ideescadeaux.webapp.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.model.repositories.IdeesRepository;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.Optional;
import java.util.Set;

/** Façade WebApp : zéro SQL, tout passe par IdeesRepository. */
public class IdeasWithInfoRepository {

    private static final Logger logger = LogManager.getLogger(IdeasWithInfoRepository.class);

    private IdeasWithInfoRepository() {}

    public static Set<Idee> getIdeasOf(User owner) {
        return IdeesRepository.getIdeasOf(owner);
    }

    public static Set<Idee> getDeletedIdeasOf(User owner) {
        return IdeesRepository.getDeletedIdeasOf(owner);
    }

    public static Set<Idee> getIdeasWhereIDoParticipateIn(User thisOne) {
        long start = System.nanoTime();
        Set<Idee> booked = IdeesRepository.getIdeasWhereIDoParticipateIn(thisOne);
        long end = System.nanoTime();
        logger.debug(MessageFormat.format(
                "Query executed in {0} ms for user {1}",
                (end - start) / 1_000_000L, thisOne));
        return booked;
    }

    public static Optional<Idee> getIdea(Integer id) {
        return IdeesRepository.getIdea(id);
    }
}