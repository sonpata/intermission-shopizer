package com.salesmanager.test.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.azure.communication.email.EmailClientBuilder;
import com.azure.core.exception.HttpResponseException;
import com.azure.core.http.HttpClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.salesmanager.core.business.modules.email.AzureEmailSenderImpl;
import com.salesmanager.core.business.modules.email.Email;
import com.sun.net.httpserver.HttpServer;

import freemarker.template.Configuration;

/** Sends emails to a local stub of the Azure Communication Services API */
public class AzureEmailSenderTest {

  private HttpServer server;
  private volatile int status = 202;
  private final AtomicReference<JsonNode> request = new AtomicReference<>();
  private final AtomicReference<String> authorization = new AtomicReference<>();
  private final AzureEmailSenderImpl sender = new AzureEmailSenderImpl();

  @Before
  public void start() throws Exception {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext("/emails:send", exchange -> {
      request.set(new ObjectMapper().readTree(exchange.getRequestBody()));
      authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
      byte[] body = (status == 202 ? "{\"id\":\"1\",\"status\":\"Running\"}"
          : "{\"error\":{\"code\":\"InvalidSender\",\"message\":\"Invalid sender\"}}").getBytes();
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.getResponseHeaders().add("Operation-Location", endpoint() + "/emails/operations/1");
      exchange.sendResponseHeaders(status, body.length);
      exchange.getResponseBody().write(body);
      exchange.close();
    });
    server.start();
    ReflectionTestUtils.setField(sender, "freemarkerMailConfiguration",
        new Configuration(Configuration.DEFAULT_INCOMPATIBLE_IMPROVEMENTS));
    // the SDK only signs https requests, so they are redirected to the stub after signing
    HttpClient http = HttpClient.createDefault();
    ReflectionTestUtils.setField(sender, "client", new EmailClientBuilder()
        .connectionString("endpoint=https://test.communication.azure.com/;accesskey=c2VjcmV0")
        .httpClient(message -> http.send(message.setUrl(endpoint() + message.getUrl().getPath())))
        .buildClient());
  }

  @After
  public void stop() {
    server.stop(0);
  }

  @Test
  public void sendsFromStoreAddress() throws Exception {
    sender.send(email());

    JsonNode message = request.get();
    assertNotNull(message);
    assertNotNull(authorization.get());
    assertEquals("store@shopizer.com", message.get("senderAddress").asText());
    assertEquals("customer@shopizer.com", message.at("/recipients/to/0/address").asText());
    assertEquals("Contact", message.at("/content/subject").asText());
    assertTrue(message.at("/content/html").asText().contains("<"));
    assertTrue(message.at("/content/html").asText().contains("Hello Azure"));
    assertTrue(message.at("/content/plainText").asText().contains("Hello Azure"));
    assertFalse(message.at("/content/plainText").asText().contains("<"));
    assertTrue(message.path("replyTo").size() == 0);
  }

  @Test
  public void sendsFromConfiguredAddress() throws Exception {
    ReflectionTestUtils.setField(sender, "senderAddress", "DoNotReply@shopizer.com");

    sender.send(email());

    assertEquals("DoNotReply@shopizer.com", request.get().get("senderAddress").asText());
    assertEquals("store@shopizer.com", request.get().at("/replyTo/0/address").asText());
  }

  @Test
  public void reportsRejectedEmail() {
    status = 400;
    assertThrows(HttpResponseException.class, () -> sender.send(email()));
  }

  @Test
  public void requiresConfiguration() {
    ReflectionTestUtils.setField(sender, "client", null);
    assertThrows(IllegalStateException.class, () -> sender.send(email()));
  }

  private String endpoint() {
    return "http://localhost:" + server.getAddress().getPort();
  }

  private static Email email() {
    Email email = new Email();
    email.setFrom("Default store");
    email.setFromEmail("store@shopizer.com");
    email.setTo("customer@shopizer.com");
    email.setSubject("Contact");
    email.setTemplateName("email_template_contact.ftl");
    for (String token : new String[] {"EMAIL_ADMIN_LABEL", "EMAIL_STORE_NAME", "EMAIL_FOOTER_COPYRIGHT",
        "EMAIL_DISCLAIMER", "EMAIL_SPAM_DISCLAIMER", "LOGOPATH", "EMAIL_CONTACT_NAME", "EMAIL_CONTACT_EMAIL",
        "EMAIL_CUSTOMER_CONTACT", "EMAIL_CONTACT_NAME_LABEL", "EMAIL_CONTACT_EMAIL_LABEL"}) {
      email.getTemplateTokens().put(token, "");
    }
    email.getTemplateTokens().put("EMAIL_CONTACT_CONTENT", "Hello Azure");
    return email;
  }

}
