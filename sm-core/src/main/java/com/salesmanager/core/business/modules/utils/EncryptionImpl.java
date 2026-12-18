package com.salesmanager.core.business.modules.utils;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.modules.utils.Encryption;

/**
 * Encrypts values with AES-256/GCM.
 * <p>
 * Encrypted values are stored as <code>v2:</code> followed by Base64. Values without that prefix were
 * written by former versions (AES-128/CBC with a fixed IV, hex encoded). They can still be read when
 * the former key is configured, and are stored in the new format the next time they are saved.
 */
public final class EncryptionImpl implements Encryption {

	private static final String PREFIX = "v2:";
	private static final byte[] AAD = PREFIX.getBytes(StandardCharsets.US_ASCII);

	private static final String LEGACY_IV = "fedcba9876543210";
	private static final String LEGACY_TRANSFORMATION = "AES/CBC/PKCS5Padding";

	private AesGcmCipher cipher;
	private String legacySecretKey;

	@Override
	public String encrypt(String value) throws Exception {
		byte[] encrypted = cipher().encrypt(value.getBytes(StandardCharsets.UTF_8), AAD);
		return PREFIX + Base64.getEncoder().encodeToString(encrypted);
	}

	@Override
	public String decrypt(String value) throws Exception {
		if (StringUtils.isBlank(value)) {
			throw new Exception("Nothing to decrypt");
		}
		if (!value.startsWith(PREFIX)) {
			return decryptLegacy(value);
		}
		byte[] encrypted = Base64.getDecoder().decode(value.substring(PREFIX.length()));
		return new String(cipher().decrypt(encrypted, AAD), StandardCharsets.UTF_8);
	}

	/**
	 * @param secretKey Base64 encoded 256 bit key
	 */
	public void setSecretKey(String secretKey) {
		byte[] key;
		try {
			key = Base64.getDecoder().decode(StringUtils.trimToEmpty(secretKey));
		} catch (IllegalArgumentException e) {
			// the cause is left out on purpose, it can quote parts of the key
			throw new IllegalArgumentException("secretKey must be Base64 encoded (openssl rand -base64 32)");
		}
		if (key.length != AesGcmCipher.KEY_LENGTH_BYTES) {
			throw new IllegalArgumentException(
					"secretKey must be a Base64 encoded 256 bit key (openssl rand -base64 32)");
		}
		this.cipher = new AesGcmCipher(key);
	}

	/**
	 * @param legacySecretKey 16 characters key of former versions, only needed to read values they wrote
	 */
	public void setLegacySecretKey(String legacySecretKey) {
		this.legacySecretKey = legacySecretKey;
	}

	private AesGcmCipher cipher() {
		if (cipher == null) {
			throw new IllegalStateException("secretKey is not configured");
		}
		return cipher;
	}

	private String decryptLegacy(String value) throws GeneralSecurityException {
		if (StringUtils.isBlank(legacySecretKey)) {
			throw new GeneralSecurityException("Value was encrypted by a former version, "
					+ "set SHOPIZER_ENCRYPTION_LEGACY_KEY to the former secretKey to read it");
		}
		Cipher legacy = Cipher.getInstance(LEGACY_TRANSFORMATION);
		legacy.init(Cipher.DECRYPT_MODE,
				new SecretKeySpec(legacySecretKey.getBytes(StandardCharsets.UTF_8), "AES"),
				new IvParameterSpec(LEGACY_IV.getBytes(StandardCharsets.UTF_8)));
		return new String(legacy.doFinal(hexToBytes(value)), StandardCharsets.UTF_8);
	}

	private static byte[] hexToBytes(String hex) {
		byte[] bytes = new byte[hex.length() / 2];
		for (int i = 0; i < bytes.length; i++) {
			bytes[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
		}
		return bytes;
	}

}
