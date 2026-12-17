package com.salesmanager.core.business.modules.utils;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.modules.utils.Encryption;

/**
 * Encrypts merchant module configuration at rest.
 *
 * <p>Current format: {@code v2:} + hex(IV || ciphertext || GCM tag), using AES-256/GCM with a
 * fresh random 96-bit IV per value. The 256-bit key is derived once from the configured secret
 * (PBKDF2-HMAC-SHA256).
 *
 * <p>Values written before this format (AES-128/CBC with a fixed IV, no prefix) can still be
 * decrypted so existing data is readable. They are re-encrypted in the v2 format the next time
 * they are saved. The legacy path will be removed once no such values remain.
 */
public final class EncryptionImpl implements Encryption {

	private static final String VERSION_PREFIX = "v2:";
	private static final String GCM_SPEC = "AES/GCM/NoPadding";
	private static final int GCM_IV_LENGTH = 12;
	private static final int GCM_TAG_BITS = 128;
	private static final int KEY_BITS = 256;
	private static final int KDF_ITERATIONS = 310_000;
	private static final byte[] KDF_SALT = "shopizer-config-encryption-v2".getBytes(StandardCharsets.UTF_8);
	private static final String KDF_SPEC = "PBKDF2WithHmacSHA256";
	private static final int MIN_SECRET_LENGTH = 16;

	// Legacy (read-only) format
	private static final String LEGACY_CYPHER_SPEC = "AES/CBC/PKCS5Padding";
	private static final String LEGACY_IV = "fedcba9876543210";

	private static final SecureRandom RANDOM = new SecureRandom();
	private String secretKey;
	private SecretKeySpec aesKey;

	@Override
	public String encrypt(String value) throws Exception {
		SecretKeySpec key = requireKey();
		byte[] iv = new byte[GCM_IV_LENGTH];
		RANDOM.nextBytes(iv);

		Cipher cipher = Cipher.getInstance(GCM_SPEC);
		cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
		byte[] ciphertext = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));

		byte[] out = new byte[iv.length + ciphertext.length];
		System.arraycopy(iv, 0, out, 0, iv.length);
		System.arraycopy(ciphertext, 0, out, iv.length, ciphertext.length);
		return VERSION_PREFIX + toHex(out);
	}

	@Override
	public String decrypt(String value) throws Exception {
		if (StringUtils.isBlank(value)) {
			throw new Exception("Nothing to decrypt");
		}

		if (value.startsWith(VERSION_PREFIX)) {
			return decryptV2(value.substring(VERSION_PREFIX.length()));
		}
		return decryptLegacy(value);
	}

	private String decryptV2(String hex) throws Exception {
		SecretKeySpec key = requireKey();
		byte[] data = fromHex(hex);
		if (data.length <= GCM_IV_LENGTH + GCM_TAG_BITS / 8) {
			throw new IllegalArgumentException("Encrypted value is too short");
		}

		Cipher cipher = Cipher.getInstance(GCM_SPEC);
		cipher.init(Cipher.DECRYPT_MODE, key,
				new GCMParameterSpec(GCM_TAG_BITS, Arrays.copyOfRange(data, 0, GCM_IV_LENGTH)));
		byte[] plain = cipher.doFinal(data, GCM_IV_LENGTH, data.length - GCM_IV_LENGTH);
		return new String(plain, StandardCharsets.UTF_8);
	}

	/**
	 * Read-only support for values written before the AES-256/GCM format. The key is the raw
	 * secret (16 bytes, AES-128) and the IV is fixed, as in the original implementation.
	 */
	private String decryptLegacy(String hex) throws Exception {
		if (secretKey == null) {
			throw new IllegalStateException("Encryption secret is not configured");
		}
		byte[] keyBytes = secretKey.getBytes(StandardCharsets.UTF_8);
		Cipher cipher = Cipher.getInstance(LEGACY_CYPHER_SPEC);
		cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyBytes, "AES"),
				new IvParameterSpec(LEGACY_IV.getBytes(StandardCharsets.UTF_8)));
		return new String(cipher.doFinal(hexToBytes(hex)), StandardCharsets.UTF_8);
	}

	private SecretKeySpec requireKey() {
		if (aesKey == null) {
			throw new IllegalStateException("Encryption secret is not configured (SHOPIZER_SECRET_KEY)");
		}
		return aesKey;
	}

	private static String toHex(byte[] data) {
		StringBuilder sb = new StringBuilder(data.length * 2);
		for (byte b : data) {
			sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
		}
		return sb.toString();
	}

	private static byte[] fromHex(String hex) {
		if (hex.length() % 2 != 0) {
			throw new IllegalArgumentException("Invalid hex length");
		}
		byte[] out = new byte[hex.length() / 2];
		for (int i = 0; i < out.length; i++) {
			int hi = Character.digit(hex.charAt(i * 2), 16);
			int lo = Character.digit(hex.charAt(i * 2 + 1), 16);
			if (hi < 0 || lo < 0) {
				throw new IllegalArgumentException("Invalid hex character");
			}
			out[i] = (byte) ((hi << 4) | lo);
		}
		return out;
	}

	private static byte[] hexToBytes(String str) {
		if (str == null || str.length() < 2) {
			return null;
		}
		return fromHex(str);
	}

	public String getSecretKey() {
		return secretKey;
	}

	/**
	 * Sets the secret the encryption key is derived from. Fails fast on a missing or short secret
	 * so the application does not start with an unusable key.
	 */
	public void setSecretKey(String secretKey) {
		if (StringUtils.isBlank(secretKey) || secretKey.length() < MIN_SECRET_LENGTH) {
			throw new IllegalArgumentException(
					"Encryption secret must be set (SHOPIZER_SECRET_KEY) and at least " + MIN_SECRET_LENGTH + " characters");
		}
		this.secretKey = secretKey;
		this.aesKey = deriveKey(secretKey);
	}

	private static SecretKeySpec deriveKey(String secret) {
		try {
			KeySpec spec = new PBEKeySpec(secret.toCharArray(), KDF_SALT, KDF_ITERATIONS, KEY_BITS);
			byte[] keyBytes = SecretKeyFactory.getInstance(KDF_SPEC).generateSecret(spec).getEncoded();
			return new SecretKeySpec(keyBytes, "AES");
		} catch (Exception e) {
			throw new IllegalStateException("Cannot derive encryption key", e);
		}
	}
}
