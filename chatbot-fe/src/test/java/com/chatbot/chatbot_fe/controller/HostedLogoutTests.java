package com.chatbot.chatbot_fe.controller;

import com.chatbot.chatbot_fe.config.LegacyIdentityTokenValidator;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HostedLogoutTests {
  @Test void unsuccessfulIdentityLogoutStillClearsLocalSessionAndWarns() {
    var controller=new LoginController(mock(LegacyIdentityTokenValidator.class));
    ReflectionTestUtils.setField(controller,"onboardingUrl","http://127.0.0.1:1");
    var session=new MockHttpSession(); session.setAttribute("access_token","test-token");
    var request=new MockHttpServletRequest(); request.setSession(session);
    var model=new ExtendedModelMap();
    assertEquals("logout",controller.logout(request,model));
    assertTrue(session.isInvalid()); assertNotNull(model.get("logoutWarning"));
  }
  @Test void logoutEndsIdentitySessionBeforeClearingLocalSession() throws Exception {
    var authorization=new AtomicReference<String>();
    var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
    server.createContext("/api/v1/onboarding/identity/logout",exchange -> {
      authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
      exchange.sendResponseHeaders(204,-1); exchange.close();
    });
    server.start();
    try {
      var controller=new LoginController(mock(LegacyIdentityTokenValidator.class));
      ReflectionTestUtils.setField(controller,"onboardingUrl","http://127.0.0.1:"+server.getAddress().getPort());
      var session=new MockHttpSession(); session.setAttribute("access_token","test-token");
      var request=new MockHttpServletRequest(); request.setSession(session);
      var model=new ExtendedModelMap();
      assertEquals("logout",controller.logout(request,model));
      assertEquals("Bearer test-token",authorization.get());
      assertTrue(session.isInvalid()); assertNull(model.get("logoutWarning"));
    } finally { server.stop(0); }
  }
}
