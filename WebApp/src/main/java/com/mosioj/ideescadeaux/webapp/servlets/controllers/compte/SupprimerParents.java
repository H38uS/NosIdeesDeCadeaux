package com.mosioj.ideescadeaux.webapp.servlets.controllers.compte;

import com.mosioj.ideescadeaux.core.model.entities.User;
import com.mosioj.ideescadeaux.core.model.repositories.ParentRelationshipRepository;
import com.mosioj.ideescadeaux.webapp.servlets.rootservlet.IdeesCadeauxPostServlet;
import com.mosioj.ideescadeaux.webapp.servlets.securitypolicy.generic.AllAccessToPostAndGet;
import com.mosioj.ideescadeaux.webapp.utils.RootingsUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.Serial;
import java.text.MessageFormat;

@WebServlet("/protected/supprimer_parents")
public class SupprimerParents extends IdeesCadeauxPostServlet<AllAccessToPostAndGet> {

    @Serial
    private static final long serialVersionUID = 7598797241503497392L;
    private static final Logger logger = LogManager.getLogger(SupprimerParents.class);

    public SupprimerParents() {
        super(new AllAccessToPostAndGet());
    }

    @Override
    public void ideesKDoPOST(HttpServletRequest request, HttpServletResponse response) throws ServletException {

        User user = thisOne;
        logger.debug(MessageFormat.format("Suppression des parents de {0}.", user));
        ParentRelationshipRepository.deleteParents(user);

        RootingsUtils.redirectToPage(MonCompte.URL, request, response);
    }

}
