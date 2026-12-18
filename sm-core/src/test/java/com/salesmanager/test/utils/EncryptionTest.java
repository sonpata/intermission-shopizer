package com.salesmanager.test.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.security.GeneralSecurityException;
import java.util.Base64;

import org.junit.Test;

import com.salesmanager.core.business.modules.utils.EncryptionImpl;

public class EncryptionTest {

	private static final String VALUE = "{\"stripe\":{\"secretKey\":\"sk_\u00e9\"}}";
	private static final String LEGACY_KEY = "0123456789abcdef";
	/** VALUE encrypted by openssl with AES-128/CBC and the fixed IV of former versions */
	private static final String LEGACY_VALUE = "428f4ad6766738904b4307494ce4eee9bb06a3de45b5ac7d5966f22b6ed4ffe7332e277293e17b4ec738c882625dd320";

	private static EncryptionImpl encryption(int keyByte) {
		byte[] key = new byte[32];
		java.util.Arrays.fill(key, (byte) keyByte);
		EncryptionImpl encryption = new EncryptionImpl();
		encryption.setSecretKey(Base64.getEncoder().encodeToString(key));
		return encryption;
	}

	@Test
	public void decryptsWhatItEncrypted() throws Exception {
		String encrypted = encryption(1).encrypt(VALUE);
		assertTrue(encrypted.startsWith("v2:"));
		assertFalse(encrypted.contains("stripe"));
		assertEquals(VALUE, encryption(1).decrypt(encrypted));
	}

	@Test
	public void sameValueIsNeverEncryptedTheSameWay() throws Exception {
		EncryptionImpl encryption = encryption(1);
		assertNotEquals(encryption.encrypt(VALUE), encryption.encrypt(VALUE));
	}

	@Test
	public void rejectsModifiedValueAndWrongKey() throws Exception {
		String encrypted = encryption(1).encrypt(VALUE);
		byte[] raw = Base64.getDecoder().decode(encrypted.substring(3));
		raw[15] ^= 1;
		String modified = "v2:" + Base64.getEncoder().encodeToString(raw);

		assertThrows(GeneralSecurityException.class, () -> encryption(1).decrypt(modified));
		assertThrows(GeneralSecurityException.class, () -> encryption(2).decrypt(encrypted));
		assertThrows(GeneralSecurityException.class, () -> encryption(1).decrypt("v2:AAAA"));
	}

	@Test
	public void readsLegacyValueOnlyWithLegacyKey() throws Exception {
		EncryptionImpl encryption = encryption(1);
		assertThrows(GeneralSecurityException.class, () -> encryption.decrypt(LEGACY_VALUE));

		encryption.setLegacySecretKey(LEGACY_KEY);
		assertEquals(VALUE, encryption.decrypt(LEGACY_VALUE));
		assertTrue(encryption.encrypt(VALUE).startsWith("v2:"));
	}

	@Test
	public void rejectsWeakOrMissingKeys() {
		EncryptionImpl encryption = new EncryptionImpl();
		for (String key : new String[] { null, "", "7070200000000007", "not base64!", "AAAAAAAAAAAAAAAAAAAAAA==" }) {
			assertThrows(IllegalArgumentException.class, () -> encryption.setSecretKey(key));
		}
	}

}
