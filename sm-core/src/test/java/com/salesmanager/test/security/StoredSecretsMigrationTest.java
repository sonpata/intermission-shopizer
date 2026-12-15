package com.salesmanager.test.security;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.salesmanager.core.business.modules.utils.EncryptionImpl;
import com.salesmanager.core.business.services.system.MerchantConfigurationService;
import com.salesmanager.core.business.services.system.StoredSecretsMigration;
import com.salesmanager.core.model.system.MerchantConfiguration;

public class StoredSecretsMigrationTest {

	private final MerchantConfigurationService service = mock(MerchantConfigurationService.class);

	@Test
	public void encryptsOldValuesOnce() throws Exception {
		EncryptionImpl encryption = EncryptionImplTest.encryption(EncryptionImplTest.KEY, EncryptionImplTest.LEGACY_KEY);
		MerchantConfiguration payment = configuration("PAYMENT", EncryptionImplTest.LEGACY_VALUE);
		MerchantConfiguration email = configuration("EMAIL_CONFIG", "{\"password\":\"x\"}");
		MerchantConfiguration other = configuration("CONFIG", "{\"allowPurchaseItems\":true}");

		migrate(encryption, payment, email, other);
		migrate(encryption, payment, email, other);

		assertEquals(EncryptionImplTest.LEGACY_JSON, encryption.decrypt(payment.getValue()));
		assertEquals("{\"password\":\"x\"}", encryption.decrypt(email.getValue()));
		assertTrue(EncryptionImpl.isCurrentFormat(payment.getValue()) && EncryptionImpl.isCurrentFormat(email.getValue()));
		assertEquals("{\"allowPurchaseItems\":true}", other.getValue());
		verify(service, times(2)).saveOrUpdate(any());
	}

	@Test
	public void keepsValuesItCannotRead() throws Exception {
		MerchantConfiguration payment = configuration("PAYMENT", EncryptionImplTest.LEGACY_VALUE);

		migrate(EncryptionImplTest.encryption(EncryptionImplTest.KEY, ""), payment);
		migrate(EncryptionImplTest.encryption(EncryptionImplTest.KEY, "0000000000000000"), payment);

		assertEquals(EncryptionImplTest.LEGACY_VALUE, payment.getValue());
		verify(service, never()).saveOrUpdate(any());
	}

	private void migrate(EncryptionImpl encryption, MerchantConfiguration... configurations) {
		when(service.list()).thenReturn(List.of(configurations));
		StoredSecretsMigration migration = new StoredSecretsMigration();
		ReflectionTestUtils.setField(migration, "merchantConfigurationService", service);
		ReflectionTestUtils.setField(migration, "encryption", encryption);
		migration.run();
	}

	private static MerchantConfiguration configuration(String key, String value) {
		MerchantConfiguration configuration = new MerchantConfiguration();
		configuration.setKey(key);
		configuration.setValue(value);
		return configuration;
	}

}
