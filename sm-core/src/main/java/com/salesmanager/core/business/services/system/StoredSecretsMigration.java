package com.salesmanager.core.business.services.system;

import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.salesmanager.core.business.constants.Constants;
import com.salesmanager.core.business.modules.utils.EncryptionImpl;
import com.salesmanager.core.model.system.MerchantConfiguration;
import com.salesmanager.core.modules.utils.Encryption;

import jakarta.inject.Inject;

/**
 * Encrypts the secrets in the store configurations again if they were written by an older version: payment and
 * shipping modules with the old cipher, the email configuration as plain text.
 */
@Component
public class StoredSecretsMigration {

	private static final Logger LOGGER = LoggerFactory.getLogger(StoredSecretsMigration.class);

	private static final Set<String> SECRET_CONFIGURATIONS = Set.of(Constants.PAYMENT_MODULES,
			Constants.SHIPPING_MODULES, Constants.EMAIL_CONFIG);

	@Inject
	private MerchantConfigurationService merchantConfigurationService;

	@Inject
	private Encryption encryption;

	/**
	 * A value that cannot be read is kept and logged. It must not keep the other stores from starting.
	 */
	public void run() {
		for (MerchantConfiguration configuration : merchantConfigurationService.list()) {
			String value = configuration.getValue();
			if (!SECRET_CONFIGURATIONS.contains(configuration.getKey()) || StringUtils.isBlank(value)
					|| EncryptionImpl.isCurrentFormat(value)) {
				continue;
			}
			try {
				boolean plainText = Constants.EMAIL_CONFIG.equals(configuration.getKey());
				String json = plainText ? value : encryption.decrypt(value);
				// the old cipher does not always detect a wrong key, never replace a value with garbage
				new ObjectMapper().readTree(json);
				configuration.setValue(encryption.encrypt(json));
				merchantConfigurationService.saveOrUpdate(configuration);
				LOGGER.info("Encrypted configuration {} (id {}) with the current cipher", configuration.getKey(),
						configuration.getId());
			} catch (JsonProcessingException e) {
				// without the message, it can contain parts of the secret
				LOGGER.error("Cannot encrypt configuration {} (id {}) with the current cipher: it is not valid JSON, "
						+ "SHOPIZER_LEGACY_SECRET_KEY is probably wrong", configuration.getKey(), configuration.getId());
			} catch (Exception e) {
				LOGGER.error("Cannot encrypt configuration {} (id {}) with the current cipher: {}",
						configuration.getKey(), configuration.getId(), e.getMessage());
			}
		}
	}

}
