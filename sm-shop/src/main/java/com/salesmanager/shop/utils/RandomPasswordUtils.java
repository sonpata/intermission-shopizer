package com.salesmanager.shop.utils;

import java.security.SecureRandom;
import java.util.Base64;

public class RandomPasswordUtils {

	private static final SecureRandom RANDOM = new SecureRandom();

	private RandomPasswordUtils() {
	}

	/**
	 * @return 24 printable characters with 144 random bits
	 */
	public static String generate() {
		byte[] bytes = new byte[18];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

}
