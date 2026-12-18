package com.mosioj.ideescadeaux.webapp.repositories;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.entities.text.Idee;
import com.mosioj.ideescadeaux.core.model.repositories.IdeesRepository;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.text.MessageFormat;
import java.util.Optional;
import java.util.Set;

/**
 * Façade WebApp : mêmes signatures qu'avant, chargement riche via IdeesRepository (JDBC + jointures).
 */
public class IdeasWithInfoRepository {

    private static final Logger logger = LogManager.getLogger(IdeasWithInfoRepository.class);

    private IdeasWithInfoRepository() {}

    /**
     * Idées actives d'une personne (owner, booking, catégorie, priorité, questions, comments, etc.).
     */
    public static Set<Idee> getIdeasOf(User owner) {
        return IdeesRepository.getIdeasOf(owner);
    }

    /**
     * Idées soft-deleted d'une personne (hors surprises filtrées côté métier si besoin).
     */
    public static Set<Idee> getDeletedIdeasOf(User owner) {
        return IdeesRepository.getDeletedIdeasOf(owner);
    }

    /**
     * Idées où {@code thisOne} participe à une réservation :
     * réservation solo, participation groupe, ou sous-réservation.
     */
    public static Set<Idee> getIdeasWhereIDoParticipateIn(User thisOne) {
        long start = System.nanoTime();
        Set<Idee> booked = IdeesRepository.getIdeasWhereIDoParticipateIn(thisOne);
        long end = System.nanoTime();
        logger.debug(MessageFormat.format(
                "Query executed in {0} ms for user {1}",
                (end - start) / 1_000_000L,
                thisOne));
        return booked;
    }

    public static Optional<Idee> getIdea(Integer id) {
        return IdeesRepository.getIdea(id);
    }
}