package com.salesmanager.test.azure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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

/**
 * Sends to a local http server which takes the role of Azure Communication Services
 */
public class AzureEmailSenderTest {

	private final List<String> requests = new CopyOnWriteArrayList<>();
	private HttpServer server;
	private volatile int status;
	private volatile String response;
	private AzureEmailSenderImpl sender;

	@BeforeEach
	public void setUp() throws Exception {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/emails:send", exchange -> {
			requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] body = response.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.getResponseHeaders().add("Operation-Location", url() + "/emails/operations/1");
			exchange.sendResponseHeaders(status, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();

		sender = new AzureEmailSenderImpl();
		ReflectionTestUtils.setField(sender, "freemarkerMailConfiguration",
				new Configuration(Configuration.VERSION_2_3_32));

		// the sdk only signs https requests, they are redirected to the local server afterwards
		HttpClient http = HttpClient.createDefault();
		ReflectionTestUtils.setField(sender, "client", new EmailClientBuilder()
				.connectionString("endpoint=https://localhost/;accesskey=c2VjcmV0")
				.httpClient(request -> http.send(request.setUrl(url() + request.getUrl().getFile())))
				.buildClient());
	}

	@AfterEach
	public void tearDown() {
		server.stop(0);
	}

	@Test
	public void sendsTheMessage() throws Exception {
		status = 202;
		response = "{\"id\":\"1\",\"status\":\"Running\"}";

		sender.send(email());

		assertEquals(1, requests.size());
		JsonNode message = new ObjectMapper().readTree(requests.get(0));
		assertEquals("store@example.com", message.at("/senderAddress").asText());
		assertEquals("customer@example.com", message.at("/recipients/to/0/address").asText());
		assertEquals("Größe", message.at("/content/subject").asText());
		assertTrue(message.at("/content/html").asText().contains("<"));
		assertTrue(message.at("/content/html").asText().contains("Hello"));
		assertTrue(message.at("/content/plainText").asText().contains("Hello"));
		assertFalse(message.at("/content/plainText").asText().contains("<"));
	}

	@Test
	public void rejectedMessageIsAnError() {
		status = 400;
		response = "{\"error\":{\"code\":\"InvalidSenderUserName\",\"message\":\"unknown sender\"}}";

		assertThrows(HttpResponseException.class, () -> sender.send(email()));
	}

	@Test
	public void missingConfigurationIsAnError() {
		ReflectionTestUtils.setField(sender, "client", null);

		assertThrows(IllegalStateException.class, () -> sender.send(email()));
	}

	private String url() {
		return "http://localhost:" + server.getAddress().getPort();
	}

	private static Email email() {
		Email email = new Email();
		email.setFrom("Default store");
		email.setFromEmail("store@example.com");
		email.setTo("customer@example.com");
		email.setSubject("Größe");
		email.setTemplateName("email_template_contact.ftl");
		for (String token : List.of("EMAIL_ADMIN_LABEL", "EMAIL_STORE_NAME", "EMAIL_FOOTER_COPYRIGHT", "EMAIL_DISCLAIMER",
				"EMAIL_SPAM_DISCLAIMER", "LOGOPATH", "EMAIL_CUSTOMER_CONTACT", "EMAIL_CONTACT_NAME_LABEL",
				"EMAIL_CONTACT_EMAIL_LABEL")) {
			email.getTemplateTokens().put(token, "");
		}
		email.getTemplateTokens().putAll(Map.of("EMAIL_CONTACT_NAME", "Test", "EMAIL_CONTACT_EMAIL", "test@example.com",
				"EMAIL_CONTACT_CONTENT", "Hello"));
		return email;
	}

}
