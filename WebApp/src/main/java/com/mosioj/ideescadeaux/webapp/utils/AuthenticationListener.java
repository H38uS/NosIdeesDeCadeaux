package com.mosioj.ideescadeaux.webapp.utils;

import com.mosioj.ideescadeaux.core.model.repositories.UsersRepository;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.context.ApplicationListener;
import org.springframework.security.authentication.event.AbstractAuthenticationEvent;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.authentication.event.InteractiveAuthenticationSuccessEvent;
import org.springframework.security.web.authentication.session.SessionFixationProtectionEvent;

/**
 * Écoute uniquement les événements d'authentification (plus les access.event deprecated).
 * Enregistré comme bean dans spring-security.xml.
 */
public class AuthenticationListener implements ApplicationListener<AbstractAuthenticationEvent> {

    private static final Logger logger = LogManager.getLogger(AuthenticationListener.class);

    @Override
    public void onApplicationEvent(AbstractAuthenticationEvent appEvent) {
        logger.trace("Event => {}", appEvent.getClass().getName());

        // Bruit normal du parcours login / session
        if (appEvent instanceof InteractiveAuthenticationSuccessEvent
                || appEvent instanceof SessionFixationProtectionEvent) {
            return;
        }

        // Connexion réussie (form-login) → maj last_login
        if (appEvent instanceof AuthenticationSuccessEvent event) {
            String email = event.getAuthentication().getName();
            logger.info("{} vient de se connecter. Détails: {}", email, event.getAuthentication().getDetails());
            UsersRepository.touch(email);
            return;
        }

        // Mauvais login / mdp (ou autre échec d'auth)
        if (appEvent instanceof AbstractAuthenticationFailureEvent event) {
            logger.warn("Tentative de connexion de {} (depuis {}) en échec.", event.getAuthentication().getName(), event.getSource());
            logger.warn("Détails : {}", event.getAuthentication().getDetails());
            logger.warn("Exception: ", event.getException());
            return;
        }

        logger.trace("Authentication event ignoré => {}", appEvent.getClass().getName());
    }
}