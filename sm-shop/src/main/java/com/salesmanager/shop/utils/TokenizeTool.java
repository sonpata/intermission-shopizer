package com.salesmanager.shop.utils;

import com.salesmanager.core.business.modules.utils.AesGcmCipher;

/**
 * Creates opaque tokens with AES-256/GCM. The key only lives as long as the application.
 */
public class TokenizeTool {

	private static final AesGcmCipher CIPHER = AesGcmCipher.withRandomKey();

	private TokenizeTool() {
	}

	public static String tokenizeString(String token) throws Exception {
		return CIPHER.encrypt(token);
	}

}
