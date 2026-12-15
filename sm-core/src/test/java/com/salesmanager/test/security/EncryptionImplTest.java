package com.salesmanager.test.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.security.GeneralSecurityException;
import java.util.Base64;

import org.junit.Test;

import com.salesmanager.core.business.modules.utils.EncryptionImpl;

public class EncryptionImplTest {

	static final String KEY = Base64.getEncoder().encodeToString("test-only-key-not-for-production".getBytes());
	static final String OTHER_KEY = Base64.getEncoder().encodeToString("another-key-not-for-production!!".getBytes());

	/** Key and value as written by the implementation before AES-256/GCM */
	static final String LEGACY_KEY = "7070200000000007";
	static final String LEGACY_VALUE = "df02614ab6600db0eb4d78e2c4df5574880d616442f22c37c8bd9b2a244fb90a5b820a0174132df9a62446a1827956f1e0905602e7d649d0440317afe67a71305063afcc5fd0cd21c32ac9bd1eaf0088";
	static final String LEGACY_JSON = "[{\"moduleCode\":\"stripe\",\"integrationKeys\":{\"secretKey\":\"é-secret\"}}]";

	static EncryptionImpl encryption(String key, String legacyKey) {
		EncryptionImpl encryption = new EncryptionImpl();
		encryption.setSecretKey(key);
		encryption.setLegacySecretKey(legacyKey);
		return encryption;
	}

	@Test
	public void encryptsWithADifferentIvEachTime() throws Exception {
		EncryptionImpl encryption = encryption(KEY, "");
		String first = encryption.encrypt("sécret");
		String second = encryption.encrypt("sécret");

		assertTrue(EncryptionImpl.isCurrentFormat(first));
		assertNotEquals(first, second);
		assertEquals("sécret", encryption.decrypt(first));
		assertEquals("sécret", encryption.decrypt(second));
	}

	@Test
	public void rejectsChangedValuesAndOtherKeys() throws Exception {
		String encrypted = encryption(KEY, "").encrypt("secret");
		int last = encrypted.length() - 5;
		String changed = encrypted.substring(0, last) + (encrypted.charAt(last) == 'A' ? 'B' : 'A')
				+ encrypted.substring(last + 1);

		assertThrows(GeneralSecurityException.class, () -> encryption(KEY, "").decrypt(changed));
		assertThrows(GeneralSecurityException.class, () -> encryption(OTHER_KEY, "").decrypt(encrypted));
	}

	@Test
	public void readsValuesOfOlderVersions() throws Exception {
		assertFalse(EncryptionImpl.isCurrentFormat(LEGACY_VALUE));
		assertEquals(LEGACY_JSON, encryption(KEY, LEGACY_KEY).decrypt(LEGACY_VALUE));

		Exception e = assertThrows(GeneralSecurityException.class, () -> encryption(KEY, "").decrypt(LEGACY_VALUE));
		assertTrue(e.getMessage().contains("SHOPIZER_LEGACY_SECRET_KEY"));
	}

	@Test
	public void requiresA256BitKey() {
		for (String key : new String[] { null, "", LEGACY_KEY, "not base64!" }) {
			Exception e = assertThrows(IllegalArgumentException.class, () -> new EncryptionImpl().setSecretKey(key));
			assertTrue(e.getMessage().contains("SHOPIZER_SECRET_KEY"));
		}
	}

}
