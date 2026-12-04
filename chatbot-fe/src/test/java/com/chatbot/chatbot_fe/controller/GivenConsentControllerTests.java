package com.chatbot.chatbot_fe.controller;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GivenConsentControllerTests {
    @Test void genericForbiddenDoesNotClaimIdentityIsUnverified() {
        String message = GivenConsentController.forbiddenMessage("");
        assertTrue(message.contains("consent service denied access"));
        assertFalse(message.contains("no verified consent identifier"));
    }
    @Test void applicationMismatchHasSpecificRecoveryInstructions() {
        String message = GivenConsentController.forbiddenMessage(
                "{\"detail\":\"This identity does not belong to the requested application.\"}");
        assertTrue(message.contains("different application"));
        assertTrue(message.contains("sign in again"));
    }
    @Test void arbitraryUpstreamErrorsAreNotExposed() {
        assertFalse(GivenConsentController.forbiddenMessage("{\"message\":\"internal secret\"}").contains("internal secret"));
        assertTrue(GivenConsentController.forbiddenMessage("<html>Forbidden</html>").contains("consent service denied access"));
    }
}
