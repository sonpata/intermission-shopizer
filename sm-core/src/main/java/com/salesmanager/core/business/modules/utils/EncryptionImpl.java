package com.salesmanager.core.business.modules.utils;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.modules.utils.Encryption;

/**
 * AES-256/GCM encryption. Output is "v2:" + Base64(iv || ciphertext || tag).
 * Values without that prefix were written by the former AES/CBC implementation and
 * can still be read when the former key is configured; they are written back in the
 * new format the next time they are saved.
 */
public final class EncryptionImpl implements Encryption {

	private static final String PREFIX = "v2:";
	private static final String KEY_SPEC = "AES";
	private static final String CIPHER_SPEC = "AES/GCM/NoPadding";
	private static final int KEY_BYTES = 32;
	private static final int IV_BYTES = 12;
	private static final int TAG_BITS = 128;

	/** Fixed IV of the former format, needed only to read existing data */
	private static final String LEGACY_IV = "fedcba9876543210";

	private final SecureRandom random = new SecureRandom();

	/** Base64 encoded 256 bit key */
	private String secretKey;

	/** Key of the former format, optional */
	private String legacySecretKey;

	@Override
	public String encrypt(String value) throws Exception {
		byte[] iv = new byte[IV_BYTES];
		random.nextBytes(iv);
		Cipher cipher = Cipher.getInstance(CIPHER_SPEC);
		cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
		byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
		byte[] output = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
		return PREFIX + Base64.getEncoder().encodeToString(output);
	}

	@Override
	public String decrypt(String value) throws Exception {
		if (StringUtils.isBlank(value)) {
			throw new IllegalArgumentException("Nothing to decrypt");
		}
		if (!value.startsWith(PREFIX)) {
			return decryptLegacy(value);
		}
		byte[] input = Base64.getDecoder().decode(value.substring(PREFIX.length()));
		Cipher cipher = Cipher.getInstance(CIPHER_SPEC);
		cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, input, 0, IV_BYTES));
		return new String(cipher.doFinal(input, IV_BYTES, input.length - IV_BYTES), StandardCharsets.UTF_8);
	}

	private SecretKeySpec key() {
		if (StringUtils.isBlank(secretKey)) {
			throw new IllegalStateException(
					"No encryption key. Set SHOPIZER_SECRET_KEY (generate one with: openssl rand -base64 32)");
		}
		byte[] key = Base64.getDecoder().decode(secretKey.trim());
		if (key.length != KEY_BYTES) {
			throw new IllegalStateException("SHOPIZER_SECRET_KEY must be 32 bytes, Base64 encoded");
		}
		return new SecretKeySpec(key, KEY_SPEC);
	}

	private String decryptLegacy(String value) throws GeneralSecurityException {
		if (StringUtils.isBlank(legacySecretKey)) {
			throw new IllegalStateException(
					"Value uses the former encryption format. Set SHOPIZER_LEGACY_SECRET_KEY to the former secretKey");
		}
		Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
		cipher.init(Cipher.DECRYPT_MODE,
				new SecretKeySpec(legacySecretKey.getBytes(StandardCharsets.UTF_8), KEY_SPEC),
				new IvParameterSpec(LEGACY_IV.getBytes(StandardCharsets.UTF_8)));
		byte[] input = new byte[value.length() / 2];
		for (int i = 0; i < input.length; i++) {
			input[i] = (byte) Integer.parseInt(value.substring(i * 2, i * 2 + 2), 16);
		}
		return new String(cipher.doFinal(input), StandardCharsets.UTF_8);
	}

	public void setSecretKey(String secretKey) {
		this.secretKey = secretKey;
	}

	public void setLegacySecretKey(String legacySecretKey) {
		this.legacySecretKey = legacySecretKey;
	}

}
