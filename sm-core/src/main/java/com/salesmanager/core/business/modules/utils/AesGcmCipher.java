package com.salesmanager.core.business.modules.utils;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256/GCM. Every value gets its own random IV, which is stored in front of the cipher text:
 * Base64(IV (12 bytes) | cipher text | tag (16 bytes)).
 */
public final class AesGcmCipher {

	private static final String ALGORITHM = "AES";
	private static final String TRANSFORMATION = "AES/GCM/NoPadding";
	private static final int KEY_BYTES = 32;
	private static final int IV_BYTES = 12;
	private static final int TAG_BITS = 128;

	private static final SecureRandom RANDOM = new SecureRandom();

	private final SecretKey key;

	private AesGcmCipher(byte[] key) {
		this.key = new SecretKeySpec(key, ALGORITHM);
	}

	/**
	 * @param base64Key 32 random bytes, Base64 encoded
	 * @throws IllegalArgumentException the key is not a Base64 encoded 256 bit key
	 */
	public static AesGcmCipher withKey(String base64Key) {
		byte[] key;
		try {
			key = Base64.getDecoder().decode(base64Key.trim());
		} catch (IllegalArgumentException e) {
			// without the cause, its message contains characters of the key
			throw new IllegalArgumentException("The key is not valid Base64");
		}
		if (key.length != KEY_BYTES) {
			throw new IllegalArgumentException("The key has to be " + KEY_BYTES + " bytes long, it has " + key.length);
		}
		return new AesGcmCipher(key);
	}

	/**
	 * Uses a new key that only exists in this object
	 */
	public static AesGcmCipher withRandomKey() {
		byte[] key = new byte[KEY_BYTES];
		RANDOM.nextBytes(key);
		return new AesGcmCipher(key);
	}

	public String encrypt(String value) throws GeneralSecurityException {
		byte[] iv = new byte[IV_BYTES];
		RANDOM.nextBytes(iv);
		Cipher cipher = Cipher.getInstance(TRANSFORMATION);
		cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
		byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
		return Base64.getEncoder()
				.encodeToString(ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
	}

	/**
	 * @throws GeneralSecurityException wrong key, or the value was changed
	 */
	public String decrypt(String value) throws GeneralSecurityException {
		byte[] data;
		try {
			data = Base64.getDecoder().decode(value);
		} catch (IllegalArgumentException e) {
			throw new GeneralSecurityException("The encrypted value is not valid Base64", e);
		}
		if (data.length < IV_BYTES + TAG_BITS / 8) {
			throw new GeneralSecurityException("The encrypted value is too short");
		}
		Cipher cipher = Cipher.getInstance(TRANSFORMATION);
		cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES));
		return new String(cipher.doFinal(data, IV_BYTES, data.length - IV_BYTES), StandardCharsets.UTF_8);
	}

}
