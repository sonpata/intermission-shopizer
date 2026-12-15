package com.salesmanager.shop.admin.security;

import org.springframework.security.core.userdetails.UserDetailsService;

public interface WebUserServices extends UserDetailsService{
	
	/**
	 * Creates the administrator of an empty database with the password from SHOPIZER_ADMIN_PASSWORD
	 */
	void createDefaultAdmin() throws Exception;

	/**
	 * @throws IllegalStateException SHOPIZER_ADMIN_PASSWORD is missing or too weak
	 */
	void checkInitialAdminPassword();

	/**
	 * Older versions, and the databases they created, have an administrator with a publicly known password. Replaces it
	 * with SHOPIZER_ADMIN_PASSWORD, or logs a warning if that is not set. Any other password is kept.
	 */
	void replaceKnownAdminPassword() throws Exception;

}
