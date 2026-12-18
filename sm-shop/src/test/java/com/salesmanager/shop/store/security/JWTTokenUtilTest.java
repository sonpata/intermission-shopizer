package com.salesmanager.shop.store.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;

import org.junit.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.util.ReflectionTestUtils;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;

public class JWTTokenUtilTest {

	private static final User USER = new User("admin", "hash", Collections.emptyList());

	private static String secret(int length, int value) {
		byte[] key = new byte[length];
		Arrays.fill(key, (byte) value);
		return Base64.getEncoder().encodeToString(key);
	}

	private static JWTTokenUtil util(String secret, long expiration) {
		JWTTokenUtil util = new JWTTokenUtil();
		ReflectionTestUtils.setField(util, "secret", secret);
		ReflectionTestUtils.setField(util, "expiration", expiration);
		util.init();
		return util;
	}

	@Test
	public void issuesAndRefreshesTokens() {
		JWTTokenUtil util = util(secret(64, 1), 60);
		String token = util.generateToken(USER);
		String header = new String(Base64.getUrlDecoder().decode(token.split("\\.")[0]));
		String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));

		assertTrue(header, header.contains("\"HS512\""));
		assertTrue(payload, payload.contains("\"aud\":\"api\""));

		String refreshed = util.refreshToken(token);
		String refreshedPayload = new String(Base64.getUrlDecoder().decode(refreshed.split("\\.")[1]));
		assertEquals("admin", util.getUsernameFromToken(refreshed));
		assertTrue(refreshedPayload, refreshedPayload.contains("\"aud\":\"api\""));
	}

	@Test
	public void rejectsForgedAndExpiredTokens() {
		String token = util(secret(64, 1), 60).generateToken(USER);
		assertThrows(SignatureException.class, () -> util(secret(64, 2), 60).getUsernameFromToken(token));

		JWTTokenUtil expired = util(secret(64, 1), -60);
		assertThrows(ExpiredJwtException.class, () -> expired.getUsernameFromToken(expired.generateToken(USER)));
	}

	@Test
	public void tokenIssuedBeforePasswordResetCannotBeRefreshed() {
		JWTTokenUtil util = util(secret(64, 1), 60);
		String token = util.generateToken(USER);
		assertTrue(util.canTokenBeRefreshedWithGrace(token, null));
		assertFalse(util.canTokenBeRefreshedWithGrace(token, new Date(System.currentTimeMillis() + 5000)));
	}

	@Test
	public void rejectsWeakSecrets() {
		for (String weak : new String[] { "", "aSecret", "not base64!", secret(32, 1) }) {
			assertThrows(IllegalStateException.class, () -> util(weak, 60));
		}
	}

}
