package com.salesmanager.test.azure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.azure.communication.email.EmailClientBuilder;
import com.azure.core.exception.HttpResponseException;
import com.azure.core.http.HttpClient;
import com.azure.core.http.HttpHeaderName;
import com.azure.core.http.HttpHeaders;
import com.azure.core.http.HttpRequest;
import com.azure.core.http.HttpResponse;
import com.salesmanager.core.business.modules.email.AzureEmailSenderImpl;
import com.salesmanager.core.business.modules.email.Email;

import freemarker.template.Configuration;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Runs the real Azure SDK against a fake transport, no Azure resource needed. */
public class AzureEmailSenderTest {

  private final List<HttpRequest> requests = new ArrayList<>();
  private final List<String> bodies = new ArrayList<>();

  @Test
  public void sendsRenderedTemplate() throws Exception {
    sender(202, "{\"id\":\"1\",\"status\":\"Running\"}").send(email());

    assertEquals("POST", requests.get(0).getHttpMethod().toString());
    assertEquals("/emails:send", requests.get(0).getUrl().getPath());
    String body = bodies.get(0);
    assertTrue(body, body.contains("\"senderAddress\":\"shop@example.com\""));
    assertTrue(body, body.contains("\"address\":\"customer@example.com\""));
    assertTrue(body, body.contains("\"subject\":\"Welcome\""));
    assertTrue(body, body.contains("<p>Hello Ada</p>"));
  }

  @Test
  public void rejectedRequestIsReported() {
    AzureEmailSenderImpl sender = sender(400,
        "{\"error\":{\"code\":\"InvalidSender\",\"message\":\"bad sender\"}}");
    assertThrows(HttpResponseException.class, () -> sender.send(email()));
  }

  @Test
  public void unconfiguredSenderNamesTheSettings() {
    AzureEmailSenderImpl sender = new AzureEmailSenderImpl();
    ReflectionTestUtils.setField(sender, "freemarkerMailConfiguration", freemarker());
    IllegalStateException e =
        assertThrows(IllegalStateException.class, () -> sender.send(email()));
    assertTrue(e.getMessage().contains("config.emailSender.azure.endpoint"));
  }

  private AzureEmailSenderImpl sender(int status, String response) {
    HttpClient transport = request -> {
      requests.add(request);
      bodies.add(request.getBodyAsBinaryData().toString());
      return Mono.just(response(request, status, response));
    };
    AzureEmailSenderImpl sender = new AzureEmailSenderImpl();
    ReflectionTestUtils.setField(sender, "freemarkerMailConfiguration", freemarker());
    ReflectionTestUtils.setField(sender, "client", new EmailClientBuilder()
        .connectionString("endpoint=https://example.invalid/;accesskey=c2VjcmV0")
        .httpClient(transport).buildClient());
    return sender;
  }

  private static Configuration freemarker() {
    return new Configuration(Configuration.VERSION_2_3_28);
  }

  private static Email email() {
    Email email = new Email();
    email.setFromEmail("shop@example.com");
    email.setTo("customer@example.com");
    email.setSubject("Welcome");
    email.setTemplateName("azure_test_template.ftl");
    email.setTemplateTokens(Collections.singletonMap("name", "Ada"));
    return email;
  }

  private static HttpResponse response(HttpRequest request, int status, String body) {
    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
    HttpHeaders headers = new HttpHeaders()
        .set(HttpHeaderName.CONTENT_TYPE, "application/json")
        .set(HttpHeaderName.fromString("Operation-Location"),
            "https://example.invalid/emails/operations/1");
    return new HttpResponse(request) {
      @Override
      public int getStatusCode() {
        return status;
      }

      @Override
      @Deprecated
      public String getHeaderValue(String name) {
        return headers.getValue(HttpHeaderName.fromString(name));
      }

      @Override
      public HttpHeaders getHeaders() {
        return headers;
      }

      @Override
      public Flux<java.nio.ByteBuffer> getBody() {
        return Flux.just(java.nio.ByteBuffer.wrap(bytes));
      }

      @Override
      public Mono<byte[]> getBodyAsByteArray() {
        return Mono.just(bytes);
      }

      @Override
      public Mono<String> getBodyAsString() {
        return Mono.just(body);
      }

      @Override
      public Mono<String> getBodyAsString(java.nio.charset.Charset charset) {
        return Mono.just(body);
      }
    };
  }
}
