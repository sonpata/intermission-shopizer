package com.salesmanager.test.shop.integration.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.junit4.SpringRunner;

import com.salesmanager.shop.application.ShopApplication;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.test.shop.common.ServicesTestSupport;

@SpringBootTest(classes = ShopApplication.class, webEnvironment = WebEnvironment.RANDOM_PORT)
@RunWith(SpringRunner.class)
public class SecurityDefaultsIntegrationTest extends ServicesTestSupport {

	private static final String PRIVATE_URL = "/api/v1/private/customers";

	@Test
	public void sensitiveActuatorEndpointsAreNotExposed() {
		for (String endpoint : new String[] { "env", "heapdump", "configprops", "beans", "loggers" }) {
			assertNotOk("/actuator/" + endpoint);
		}
		ResponseEntity<String> health = testRestTemplate.getForEntity("/actuator/health", String.class);
		assertEquals(HttpStatus.OK, health.getStatusCode());
		assertTrue(health.getBody(), !health.getBody().contains("details"));
	}

	@Test
	public void formerDefaultAdminPasswordIsRejected() {
		ResponseEntity<String> response = testRestTemplate.postForEntity("/api/v1/private/login",
				new HttpEntity<>(new AuthenticationRequest("admin@shopizer.com", "password")), String.class);
		assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
	}

	@Test
	public void onlyTokensWithValidSignatureAreAccepted() {
		HttpHeaders valid = getHeader();
		assertEquals(HttpStatus.OK, call(valid));

		HttpHeaders forged = new HttpHeaders();
		String token = valid.getFirst("Authorization");
		forged.add("Authorization", token.substring(0, token.lastIndexOf('.') + 1) + "AAAA");
		assertEquals(HttpStatus.UNAUTHORIZED, call(forged));
	}

	@Test
	public void apiDocumentationIsAvailable() {
		ResponseEntity<String> docs = testRestTemplate.getForEntity("/v2/api-docs", String.class);
		assertEquals(HttpStatus.OK, docs.getStatusCode());
		assertTrue(docs.getBody().contains("/api/v1/private/login"));
		assertEquals(HttpStatus.OK, testRestTemplate.getForEntity("/swagger-ui.html", String.class).getStatusCode());
	}

	private HttpStatus call(HttpHeaders headers) {
		return testRestTemplate.exchange(PRIVATE_URL, HttpMethod.GET, new HttpEntity<>(headers), String.class)
				.getStatusCode();
	}

	private void assertNotOk(String url) {
		HttpStatus status = testRestTemplate.getForEntity(url, String.class).getStatusCode();
		assertEquals(url, HttpStatus.NOT_FOUND, status);
	}

}
