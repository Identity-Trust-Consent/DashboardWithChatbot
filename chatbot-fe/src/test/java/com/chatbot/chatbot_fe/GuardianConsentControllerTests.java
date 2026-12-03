package com.chatbot.chatbot_fe;

import com.chatbot.chatbot_fe.controller.GuardianConsentController;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GuardianConsentControllerTests {
 @Test void signedInSessionIsUsedToRelayGuardianNoticeAndDecision() throws Exception {
  var authorization=new AtomicReference<String>(); var path=new AtomicReference<String>(); var body=new AtomicReference<String>();
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",exchange->{
   authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));path.set(exchange.getRequestURI().getPath());
   body.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
   byte[] response="{\"success\":true}".getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,response.length);exchange.getResponseBody().write(response);exchange.close();
  });server.start();
  try {
   @SuppressWarnings("unchecked") ObjectProvider<OAuth2AuthorizedClientRepository> clients=mock(ObjectProvider.class);
   var controller=new GuardianConsentController("http://127.0.0.1:"+server.getAddress().getPort(),"app_test","http://localhost:3000",clients);
   assertEquals("redirect:http://localhost:3000/identity/guardian-consents",controller.list());
   var request=new MockHttpServletRequest();request.getSession(true).setAttribute("access_token","parent-token");
   assertTrue(controller.eligibility(request,null).getStatusCode().is2xxSuccessful());
   assertEquals("Bearer parent-token",authorization.get());
   assertEquals("/api/v1/integration/applications/app_test/guardian-consents/eligibility",path.get());
   assertTrue(controller.given(request,null).getStatusCode().is2xxSuccessful());
   assertEquals("/api/v1/integration/applications/app_test/guardian-consents/given",path.get());
   assertTrue(controller.selfGiven(request,null).getStatusCode().is2xxSuccessful());
   assertEquals("/api/v1/integration/applications/app_test/guardian-consents/self-given",path.get());
   assertTrue(controller.openNotice(3L,Map.of("code","123456"),request,null).getStatusCode().is2xxSuccessful());
   assertEquals("Bearer parent-token",authorization.get());assertEquals("/api/v1/integration/applications/app_test/guardian-consents/3/notice",path.get());
   assertTrue(body.get().contains("123456"));
   assertTrue(controller.acceptNotice(3L,Map.of("selectedRuleIds",java.util.List.of(1),"declaration",true),request,null).getStatusCode().is2xxSuccessful());
   assertTrue(path.get().endsWith("/3/accept"));assertTrue(body.get().contains("selectedRuleIds"));
   assertThrows(org.springframework.web.server.ResponseStatusException.class,()->controller.requests(new MockHttpServletRequest(),null));
  } finally {server.stop(0);}
 }
}
