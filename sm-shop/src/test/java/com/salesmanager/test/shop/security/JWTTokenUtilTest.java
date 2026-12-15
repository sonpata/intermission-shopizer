package com.salesmanager.test.shop.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.util.ReflectionTestUtils;

import com.salesmanager.shop.store.security.JWTTokenUtil;
import com.salesmanager.shop.utils.TokenizeTool;
import com.salesmanager.test.shop.common.TestSecrets;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;

public class JWTTokenUtilTest {

	private static final User USER = new User("someone", "", List.of());

	@Test
	public void createsAndRefreshesTokens() {
		JWTTokenUtil util = util(TestSecrets.random(64), 60L);
		String token = util.generateToken(USER);

		assertEquals("someone", util.getUsernameFromToken(token));
		assertEquals("someone", util.getUsernameFromToken(util.refreshToken(token)));
		String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
		assertTrue(payload.contains("\"aud\":\"api\""), payload);
	}

	@Test
	public void rejectsExpiredTokensAndOtherKeys() {
		String secret = TestSecrets.random(64);
		String expired = util(secret, -60L).generateToken(USER);
		String foreign = util(TestSecrets.random(64), 60L).generateToken(USER);
		JWTTokenUtil util = util(secret, 60L);

		assertThrows(ExpiredJwtException.class, () -> util.getUsernameFromToken(expired));
		assertThrows(SignatureException.class, () -> util.getUsernameFromToken(foreign));
	}

	@Test
	public void requiresAStrongKey() {
		for (String secret : new String[] { "", "aSecret", TestSecrets.random(32) }) {
			Exception e = assertThrows(IllegalStateException.class, () -> util(secret, 60L));
			assertTrue(e.getMessage().contains("JWT_SECRET"), e.getMessage());
		}
	}

	@Test
	public void tokenizes() throws Exception {
		assertTrue(TokenizeTool.tokenizeString("value").length() > 0);
	}

	private static JWTTokenUtil util(String secret, Long expiration) {
		JWTTokenUtil util = new JWTTokenUtil();
		ReflectionTestUtils.setField(util, "secret", secret);
		ReflectionTestUtils.setField(util, "expiration", expiration);
		ReflectionTestUtils.invokeMethod(util, "init");
		return util;
	}

}
