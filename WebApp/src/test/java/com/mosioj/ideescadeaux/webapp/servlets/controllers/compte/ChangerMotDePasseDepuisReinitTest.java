package com.mosioj.ideescadeaux.webapp.servlets.controllers.compte;

import com.mosioj.ideescadeaux.core.model.repositories.UserChangePwdRequestRepository;
import com.mosioj.ideescadeaux.webapp.servlets.AbstractTestServletWebApp;
import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChangerMotDePasseDepuisReinitTest extends AbstractTestServletWebApp {

    public ChangerMotDePasseDepuisReinitTest() {
        super(new ChangerMotDePasseDepuisReinit());
    }

    @Test
    public void userCanUpdateTheirPwdWithAToken() {

        // Delete previous request
        UserChangePwdRequestRepository.deleteAssociation(friendOfFirefox.id);

        // Create the request
        int token = new Random().nextInt();
        UserChangePwdRequestRepository.insertRequest(friendOfFirefox.id, token);
        assertTrue(UserChangePwdRequestRepository.isAValidCombinaison(friendOfFirefox, token));

        // Do the request
        bindPostRequestParam("userIdParam", friendOfFirefox.id);
        bindPostRequestParam("tokenId", token);
        bindPostRequestParam("pwd1", "thenewmdp12");
        bindPostRequestParam("pwd2", "thenewmdp12");
        doTestPost();

        // Verify
        assertFalse(UserChangePwdRequestRepository.isAValidCombinaison(friendOfFirefox, token));
    }
}