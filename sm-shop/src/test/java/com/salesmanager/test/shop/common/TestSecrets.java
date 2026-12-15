package com.salesmanager.test.shop.common;

import java.security.SecureRandom;
import java.util.Base64;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Sets the secrets the application requires to random values, new ones for every test run.
 * Registered in META-INF/spring.factories.
 */
public class TestSecrets implements ApplicationContextInitializer<ConfigurableApplicationContext> {

	public static final String ADMIN_PASSWORD = random(18);

	static {
		System.setProperty("SHOPIZER_ADMIN_PASSWORD", ADMIN_PASSWORD);
		System.setProperty("SHOPIZER_SECRET_KEY", random(32));
		System.setProperty("JWT_SECRET", random(64));
	}

	@Override
	public void initialize(ConfigurableApplicationContext applicationContext) {
		// everything is done when the class is loaded
	}

	public static String random(int bytes) {
		byte[] value = new byte[bytes];
		new SecureRandom().nextBytes(value);
		return Base64.getEncoder().encodeToString(value);
	}

}
