package com.salesmanager.core.business.modules.utils;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.apache.commons.lang3.StringUtils;

import com.salesmanager.core.modules.utils.Encryption;

/**
 * Encrypts the secrets kept in the database with AES-256/GCM.
 * <p>
 * Values written by older versions (AES-128/CBC with a fixed IV, hex encoded) can still be read if the key they were
 * encrypted with is set as legacy key. They are never written.
 */
public final class EncryptionImpl implements Encryption {

	/** Marks the format, the old one is plain hex */
	private static final String PREFIX = "{AES-GCM}";

	private static final String LEGACY_TRANSFORMATION = "AES/CBC/PKCS5Padding";
	private static final byte[] LEGACY_IV = "fedcba9876543210".getBytes(StandardCharsets.US_ASCII);

	private AesGcmCipher cipher;
	private String legacySecretKey;

	@Override
	public String encrypt(String value) throws Exception {
		return PREFIX + cipher.encrypt(value);
	}

	@Override
	public String decrypt(String value) throws Exception {
		if (StringUtils.isBlank(value)) {
			throw new Exception("Nothing to decrypt");
		}
		return isCurrentFormat(value) ? cipher.decrypt(value.substring(PREFIX.length())) : decryptLegacy(value);
	}

	/**
	 * @return false if the value comes from an older version and should be encrypted again
	 */
	public static boolean isCurrentFormat(String value) {
		return value.startsWith(PREFIX);
	}

	private String decryptLegacy(String value) throws GeneralSecurityException {
		if (StringUtils.isBlank(legacySecretKey)) {
			throw new GeneralSecurityException("The value was encrypted by an older version. "
					+ "Set SHOPIZER_LEGACY_SECRET_KEY to the previous value of the property secretKey");
		}
		Cipher legacy = Cipher.getInstance(LEGACY_TRANSFORMATION);
		legacy.init(Cipher.DECRYPT_MODE, new SecretKeySpec(legacySecretKey.getBytes(StandardCharsets.UTF_8), "AES"),
				new IvParameterSpec(LEGACY_IV));
		return new String(legacy.doFinal(HexFormat.of().parseHex(value)), StandardCharsets.UTF_8);
	}

	public void setSecretKey(String secretKey) {
		if (StringUtils.isBlank(secretKey)) {
			throw new IllegalArgumentException("No encryption key configured. Set the environment variable "
					+ "SHOPIZER_SECRET_KEY, create a key with: openssl rand -base64 32");
		}
		try {
			this.cipher = AesGcmCipher.withKey(secretKey);
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException("Invalid encryption key (SHOPIZER_SECRET_KEY), create one with: "
					+ "openssl rand -base64 32. " + e.getMessage(), e);
		}
	}

	public void setLegacySecretKey(String legacySecretKey) {
		this.legacySecretKey = legacySecretKey;
	}

}
