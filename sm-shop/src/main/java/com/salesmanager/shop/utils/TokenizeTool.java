package com.salesmanager.shop.utils;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Encrypts short strings with AES-256/GCM. Output is Base64(IV || ciphertext || tag).
 *
 * <p>The key is generated at class load and is not persisted, so values can only be
 * decrypted by this JVM instance.
 */
public class TokenizeTool {

	private final static String CIPHER = "AES/GCM/NoPadding";
	private static final int GCM_IV_LENGTH = 12;
	private static final int GCM_TAG_BITS = 128;

	private static final Logger LOGGER = LoggerFactory.getLogger(TokenizeTool.class);

	private static final SecureRandom RANDOM = new SecureRandom();

	private TokenizeTool(){}

	private static SecretKey key = null;

	static {
		try {
			KeyGenerator keygen = KeyGenerator.getInstance("AES");
			keygen.init(256);
			key = keygen.generateKey();
		} catch (Exception e) {
			LOGGER.error("Cannot generate key", e);
		}
	}

	public static String tokenizeString(String token) throws Exception {
		if (key == null) {
			throw new IllegalStateException("Encryption key is not available");
		}

		byte[] iv = new byte[GCM_IV_LENGTH];
		RANDOM.nextBytes(iv);

		Cipher aes = Cipher.getInstance(CIPHER);
		aes.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
		byte[] ciphertext = aes.doFinal(token.getBytes(StandardCharsets.UTF_8));

		byte[] out = new byte[iv.length + ciphertext.length];
		System.arraycopy(iv, 0, out, 0, iv.length);
		System.arraycopy(ciphertext, 0, out, iv.length, ciphertext.length);
		return Base64.getEncoder().encodeToString(out);
	}

}
