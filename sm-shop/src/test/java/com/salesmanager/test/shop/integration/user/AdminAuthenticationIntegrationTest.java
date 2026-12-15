package com.salesmanager.test.shop.integration.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.store.security.AuthenticationRequest;
import com.salesmanager.test.shop.common.ServicesTestSupport;

public class AdminAuthenticationIntegrationTest extends ServicesTestSupport {

	private static final String USERS = "/api/v1/private/users";

	@Test
	public void unknownUserAndWrongPasswordGetTheSameAnswer() {
		ResponseEntity<String> wrongPassword = login("admin@shopizer.com", "wrong");
		ResponseEntity<String> unknownUser = login("nobody@shopizer.com", "wrong");

		assertEquals(HttpStatus.UNAUTHORIZED, wrongPassword.getStatusCode());
		assertEquals(HttpStatus.UNAUTHORIZED, unknownUser.getStatusCode());
		assertEquals(wrongPassword.getBody(), unknownUser.getBody());
	}

	@Test
	public void sessionCookieKeepsTheAuthentication() {
		ResponseEntity<String> withToken = get(getHeader());
		assertEquals(HttpStatus.OK, withToken.getStatusCode());
		String cookie = withToken.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
		assertNotNull(cookie);

		HttpHeaders cookieOnly = new HttpHeaders();
		cookieOnly.add(HttpHeaders.COOKIE, cookie.split(";")[0]);
		assertEquals(HttpStatus.OK, get(cookieOnly).getStatusCode());
		assertEquals(HttpStatus.UNAUTHORIZED, get(new HttpHeaders()).getStatusCode());
	}

	private ResponseEntity<String> login(String user, String password) {
		return testRestTemplate.postForEntity("/api/v1/private/login",
				new HttpEntity<>(new AuthenticationRequest(user, password)), String.class);
	}

	private ResponseEntity<String> get(HttpHeaders headers) {
		return testRestTemplate.exchange(USERS, HttpMethod.GET, new HttpEntity<>(headers), String.class);
	}

}
