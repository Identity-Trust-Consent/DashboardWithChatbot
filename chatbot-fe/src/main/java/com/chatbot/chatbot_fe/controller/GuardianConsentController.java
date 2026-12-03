package com.chatbot.chatbot_fe.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/identity/guardian-consents")
public class GuardianConsentController {
  private final RestClient api; private final String app; private final String identityUi;
  private final ObjectProvider<OAuth2AuthorizedClientRepository> clients;
  public GuardianConsentController(@Value("${identity.os.integration-url:http://localhost:8081}") String base,
      @Value("${identity.os.client-id}") String app,
      @Value("${identity.os.base-url:http://localhost:3000}") String identityUi,
      ObjectProvider<OAuth2AuthorizedClientRepository> clients) {
    this.api=RestClient.create(base);this.app=app;this.identityUi=identityUi.replaceAll("/$", "");this.clients=clients;
  }
  private String token(HttpServletRequest request,Authentication authentication) {
    HttpSession session=request.getSession(false);
    String value=session==null?null:(String)session.getAttribute("access_token");
    var repo=clients.getIfAvailable();
    if((value==null || value.isBlank()) && repo!=null) {
      OAuth2AuthorizedClient client=repo.loadAuthorizedClient("identityos",authentication,request);
      if(client!=null) value=client.getAccessToken().getTokenValue();
    }
    if(value==null || value.isBlank()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sign in with Identity OS.");
    return value;
  }
  private String path() { return "/api/v1/integration/applications/"+app+"/guardian-consents"; }
  @GetMapping public String list() {
    return "redirect:" + identityUi + "/identity/guardian-consents";
  }
  @GetMapping("/api/csrf") @ResponseBody
  public Map<String,String> csrf(org.springframework.security.web.csrf.CsrfToken csrf) {
    return Map.of("headerName",csrf.getHeaderName(),"token",csrf.getToken());
  }
  @GetMapping("/api/requests") @ResponseBody
  public org.springframework.http.ResponseEntity<String> requests(HttpServletRequest request, Authentication auth) {
    return forward("GET", "", null, request, auth);
  }
  @GetMapping("/api/eligibility") @ResponseBody
  public org.springframework.http.ResponseEntity<String> eligibility(HttpServletRequest request, Authentication auth) {
    return forward("GET", "/eligibility", null, request, auth);
  }
  @GetMapping("/api/given") @ResponseBody
  public org.springframework.http.ResponseEntity<String> given(HttpServletRequest request, Authentication auth) {
    return forward("GET", "/given", null, request, auth);
  }
  @GetMapping("/api/self-given") @ResponseBody
  public org.springframework.http.ResponseEntity<String> selfGiven(HttpServletRequest request, Authentication auth) {
    return forward("GET", "/self-given", null, request, auth);
  }
  @PostMapping("/api/{id}/code") @ResponseBody
  public org.springframework.http.ResponseEntity<String> requestCode(@PathVariable long id,HttpServletRequest request,Authentication auth) {
    return forward("POST", "/"+id+"/code", Map.of(), request, auth);
  }
  @PostMapping("/api/{id}/notice") @ResponseBody
  public org.springframework.http.ResponseEntity<String> openNotice(@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletRequest request,Authentication auth) {
    return forward("POST", "/"+id+"/notice", body, request, auth);
  }
  @PostMapping("/api/{id}/decline") @ResponseBody
  public org.springframework.http.ResponseEntity<String> declineNotice(@PathVariable long id,HttpServletRequest request,Authentication auth) {
    return forward("POST", "/"+id+"/decline", Map.of(), request, auth);
  }
  @PostMapping("/api/{id}/accept") @ResponseBody
  public org.springframework.http.ResponseEntity<String> acceptNotice(@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletRequest request,Authentication auth) {
    return forward("POST", "/"+id+"/accept", body, request, auth);
  }
  private org.springframework.http.ResponseEntity<String> forward(String method,String suffix,Object body,HttpServletRequest request,Authentication auth) {
    try {
      var spec=api.method(org.springframework.http.HttpMethod.valueOf(method)).uri(path()+suffix)
          .headers(h->h.setBearerAuth(token(request,auth)));
      if(body!=null) spec.body(body);
      var result=spec.retrieve().body(String.class);
      return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
          .contentType(org.springframework.http.MediaType.APPLICATION_JSON).body(result);
    } catch (org.springframework.web.client.RestClientResponseException e) {
      return org.springframework.http.ResponseEntity.status(e.getStatusCode()).cacheControl(org.springframework.http.CacheControl.noStore())
          .contentType(org.springframework.http.MediaType.APPLICATION_JSON).body(e.getResponseBodyAsString());
    } catch (org.springframework.web.client.RestClientException e) {
      return org.springframework.http.ResponseEntity.status(503).cacheControl(org.springframework.http.CacheControl.noStore())
          .contentType(org.springframework.http.MediaType.APPLICATION_JSON).body("{\"message\":\"Unable to reach Identity OS.\"}");
    }
  }
  @PostMapping("/{id}/code") public String code(@PathVariable long id,HttpServletRequest request,Authentication auth,Model model) {
    try {api.post().uri(path()+"/"+id+"/code").headers(h->h.setBearerAuth(token(request,auth))).retrieve().toBodilessEntity();model.addAttribute("codeId",id);}
    catch(Exception e) {model.addAttribute("error","Unable to send the code. Try again after any existing code expires.");}
    return "guardian-consent";
  }
  @PostMapping("/{id}/notice") public String notice(@PathVariable long id,@RequestParam String code,HttpServletRequest request,Authentication auth,Model model) {
    try {var data=api.post().uri(path()+"/"+id+"/notice").headers(h->h.setBearerAuth(token(request,auth))).body(Map.of("code",code)).retrieve().body(Map.class);model.addAttribute("notice",data);model.addAttribute("noticeId",id);}
    catch(Exception e) {model.addAttribute("error","The code could not be verified or the consent service is unavailable. Try again.");model.addAttribute("codeId",id);}
    return "guardian-consent";
  }
  @PostMapping("/{id}/accept") public String accept(@PathVariable long id,@RequestParam(value="selected",required=false) List<Integer> selected,
      @RequestParam(value="declaration",defaultValue="false") boolean declaration,HttpServletRequest request,Authentication auth,Model model) {
    try {api.post().uri(path()+"/"+id+"/accept").headers(h->h.setBearerAuth(token(request,auth))).body(Map.of("selectedRuleIds",selected==null?List.of():selected,"declaration",declaration)).retrieve().toBodilessEntity();model.addAttribute("success","Consent saved and the minor account is active.");}
    catch(Exception e) {model.addAttribute("error","Consent could not be completed. Return to the request and try again.");}
    return "guardian-consent";
  }
}
