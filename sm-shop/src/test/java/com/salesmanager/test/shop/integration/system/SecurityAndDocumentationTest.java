package com.salesmanager.test.shop.integration.system;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import com.fasterxml.jackson.databind.JsonNode;
import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.test.shop.common.ServicesTestSupport;

/**
 * Covers the security filter chains and the OpenAPI documentation
 */
public class SecurityAndDocumentationTest extends ServicesTestSupport {

	private static final String PRIVATE_API = "/api/v1/private/users";

	@Test
	public void privateApiNeedsAToken() {
		assertEquals(HttpStatus.UNAUTHORIZED, get(PRIVATE_API, new HttpHeaders()));
		assertEquals(HttpStatus.UNAUTHORIZED, get("/api/v1/auth/customer/profile", new HttpHeaders()));
		assertEquals(HttpStatus.OK, get(PRIVATE_API, getHeader()));
	}

	@Test
	public void publicApiIsOpen() {
		assertEquals(HttpStatus.OK, get("/api/v1/store/DEFAULT", new HttpHeaders()));
	}

	@Test
	public void trailingSlashIsStillAccepted() {
		assertEquals(HttpStatus.OK, get("/api/v1/store/DEFAULT/", new HttpHeaders()));
		assertEquals(HttpStatus.UNAUTHORIZED, get(PRIVATE_API + "/", new HttpHeaders()));
	}

	@Test
	public void wrongPasswordIsRejected() {
		for (String user : new String[] { "admin@shopizer.com", "nobody@shopizer.com" }) {
			assertEquals(HttpStatus.UNAUTHORIZED,
					testRestTemplate.postForEntity("/api/v1/private/login",
							new HttpEntity<>(new AuthenticationRequest(user, "wrong")), String.class).getStatusCode());
		}
	}

	@Test
	public void apiIsDocumented() {
		ResponseEntity<JsonNode> response = testRestTemplate.getForEntity("/v3/api-docs", JsonNode.class);
		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertTrue(MediaType.APPLICATION_JSON.isCompatibleWith(response.getHeaders().getContentType()));

		JsonNode paths = response.getBody().get("paths");
		assertNotNull(paths.at("/~1api~1v2~1products/get").get("responses"));
		// declared in a @Controller, without @ResponseBody
		assertNotNull(paths.at("/~1api~1v1~1private~1login/post").get("responses"));

		assertEquals(HttpStatus.OK, get("/swagger-ui/index.html", new HttpHeaders()));
	}

	private HttpStatusCode get(String path, HttpHeaders headers) {
		return testRestTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class).getStatusCode();
	}

}
