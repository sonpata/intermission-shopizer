package com.salesmanager.test.shop.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import com.salesmanager.shop.store.security.services.CredentialsServiceImpl;
import com.salesmanager.shop.utils.SanitizeUtils;
import com.salesmanager.shop.utils.TokenizeTool;

public class SecurityUtilsTest {

	@Test
	public void tokensAreUrlSafeAndUnique() throws Exception {
		String token = TokenizeTool.tokenizeString("order-1");
		assertTrue(token, token.matches("[A-Za-z0-9_-]+"));
		assertNotEquals(token, TokenizeTool.tokenizeString("order-1"));
	}

	@Test
	public void generatedPasswordsFollowThePasswordRules() throws Exception {
		CredentialsServiceImpl credentials = new CredentialsServiceImpl();
		Set<String> passwords = new HashSet<>();
		for (int i = 0; i < 200; i++) {
			String password = credentials.generatePassword(null, null);
			credentials.validateCredentials(password, password, null, null);
			passwords.add(password);
		}
		assertEquals(200, passwords.size());
	}

	@Test
	public void sanitizerRemovesScripts() {
		String clean = SanitizeUtils.getSafeString("<b>ok</b><script>alert(1)</script>");
		assertTrue(clean, clean.contains("ok"));
		assertFalse(clean, clean.contains("script"));
	}

}
