package com.salesmanager.core.business.modules.utils;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256 in GCM mode. Every message gets a fresh random nonce, which is
 * prepended to the output: nonce (12 bytes) | ciphertext | tag (16 bytes).
 */
public final class AesGcmCipher {

	public static final int KEY_LENGTH_BYTES = 32;

	private static final String TRANSFORMATION = "AES/GCM/NoPadding";
	private static final int NONCE_LENGTH_BYTES = 12;
	private static final int TAG_LENGTH_BITS = 128;

	private final SecureRandom random = new SecureRandom();
	private final SecretKey key;

	public AesGcmCipher(byte[] key) {
		if (key == null || key.length != KEY_LENGTH_BYTES) {
			throw new IllegalArgumentException("AES-256 requires a key of exactly " + KEY_LENGTH_BYTES + " bytes");
		}
		this.key = new SecretKeySpec(key, "AES");
	}

	/**
	 * @param aad additional data that is authenticated but not encrypted; the same value is required to decrypt
	 */
	public byte[] encrypt(byte[] plaintext, byte[] aad) throws GeneralSecurityException {
		byte[] nonce = new byte[NONCE_LENGTH_BYTES];
		random.nextBytes(nonce);

		Cipher cipher = Cipher.getInstance(TRANSFORMATION);
		cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
		cipher.updateAAD(aad);
		byte[] encrypted = cipher.doFinal(plaintext);

		return ByteBuffer.allocate(nonce.length + encrypted.length).put(nonce).put(encrypted).array();
	}

	/**
	 * @throws GeneralSecurityException if the key is wrong or the message was modified
	 */
	public byte[] decrypt(byte[] message, byte[] aad) throws GeneralSecurityException {
		if (message.length < NONCE_LENGTH_BYTES + TAG_LENGTH_BITS / 8) {
			throw new GeneralSecurityException("Encrypted message is too short");
		}
		Cipher cipher = Cipher.getInstance(TRANSFORMATION);
		cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, message, 0, NONCE_LENGTH_BYTES));
		cipher.updateAAD(aad);
		return cipher.doFinal(message, NONCE_LENGTH_BYTES, message.length - NONCE_LENGTH_BYTES);
	}

}
