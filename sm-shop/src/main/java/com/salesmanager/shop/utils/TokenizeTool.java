package com.salesmanager.shop.utils;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

import com.salesmanager.core.business.modules.utils.AesGcmCipher;

/**
 * Creates opaque tokens with AES-256/GCM. The key is random and lives as long as the JVM.
 */
public class TokenizeTool {

	private static final byte[] AAD = "token".getBytes(StandardCharsets.US_ASCII);

	private static final AesGcmCipher CIPHER = new AesGcmCipher(randomKey());

	private TokenizeTool() {}

	public static String tokenizeString(String token) throws Exception {
		byte[] encrypted = CIPHER.encrypt(token.getBytes(StandardCharsets.UTF_8), AAD);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(encrypted);
	}

	private static byte[] randomKey() {
		byte[] key = new byte[AesGcmCipher.KEY_LENGTH_BYTES];
		new SecureRandom().nextBytes(key);
		return key;
	}

}
