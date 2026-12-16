package com.salesmanager.shop.application.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

import com.salesmanager.shop.admin.security.UserAuthenticationSuccessHandler;
import com.salesmanager.shop.admin.security.WebUserServices;
import com.salesmanager.shop.store.controller.customer.facade.CustomerFacade;
import com.salesmanager.shop.store.security.AuthenticationTokenFilter;
import com.salesmanager.shop.store.security.ServicesAuthenticationSuccessHandler;
import com.salesmanager.shop.store.security.admin.JWTAdminAuthenticationProvider;
import com.salesmanager.shop.store.security.admin.JWTAdminServicesImpl;
import com.salesmanager.shop.store.security.customer.JWTCustomerAuthenticationProvider;
import com.salesmanager.shop.store.security.services.CredentialsService;
import com.salesmanager.shop.store.security.services.CredentialsServiceImpl;

/**
 * Main entry point for security - admin - customer - auth - private - services
 * 
 * @author dur9213
 *
 */
@Configuration
@EnableWebSecurity
public class MultipleEntryPointsSecurityConfig {

	private static final String API_VERSION = "/api/v*";

	@Bean
	public AuthenticationTokenFilter authenticationTokenFilter() {
		return new AuthenticationTokenFilter();
	}
	
	@Bean
	public CredentialsService credentialsService() {
		return new CredentialsServiceImpl();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public UserAuthenticationSuccessHandler userAuthenticationSuccessHandler() {
		return new UserAuthenticationSuccessHandler();
	}

	@Bean
	public ServicesAuthenticationSuccessHandler servicesAuthenticationSuccessHandler() {
		return new ServicesAuthenticationSuccessHandler();
	}

	@Bean
	public CustomerFacade customerFacade() {
		return new com.salesmanager.shop.store.controller.customer.facade.CustomerFacadeImpl();
	}

	
	
	@Bean
	public WebSecurityCustomizer webSecurityCustomizer() {
		return web -> web.ignoring().requestMatchers(ant("/"), ant("/error"), ant("/resources/**"),
				ant("/static/**"), ant("/services/public/**"), ant("/swagger-ui.html"));
	}

	/*
	 * Authentication managers. Each one is used by a dedicated login flow.
	 */

	@Bean("customerAuthenticationManager")
	public AuthenticationManager customerAuthenticationManager(
			@Qualifier("customerDetailsService") UserDetailsService customerDetailsService) {
		return new ProviderManager(daoProvider(customerDetailsService));
	}

	@Bean("jwtCustomerAuthenticationManager")
	public AuthenticationManager jwtCustomerAuthenticationManager(
			@Qualifier("jwtCustomerDetailsService") UserDetailsService jwtCustomerDetailsService) {
		return new ProviderManager(daoProvider(jwtCustomerDetailsService));
	}

	@Bean("jwtAdminAuthenticationManager")
	public AuthenticationManager jwtAdminAuthenticationManager(JWTAdminServicesImpl jwtUserDetailsService,
			JWTAdminAuthenticationProvider adminAuthenticationProvider) {
		return new ProviderManager(adminAuthenticationProvider, daoProvider(jwtUserDetailsService));
	}

	@Bean
	public JWTAdminAuthenticationProvider adminAuthenticationProvider(JWTAdminServicesImpl jwtUserDetailsService) {
		JWTAdminAuthenticationProvider provider = new JWTAdminAuthenticationProvider();
		provider.setUserDetailsService(jwtUserDetailsService);
		return provider;
	}

	private DaoAuthenticationProvider daoProvider(UserDetailsService userDetailsService) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
		provider.setUserDetailsService(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder());
		return provider;
	}

	/**
	 * shop / customer
	 */
	@Bean
	@Order(1)
	public SecurityFilterChain shopFilterChain(HttpSecurity http,
			@Qualifier("customerAuthenticationManager") AuthenticationManager authenticationManager) throws Exception {
		http
			.securityMatcher(ant("/shop/**"))
			.authenticationManager(authenticationManager)
			.csrf(AbstractHttpConfigurer::disable)
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(ant("/shop/")).permitAll()
					.requestMatchers(ant("/shop/**")).permitAll()
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(shopAuthenticationEntryPoint()))
			.logout(logout -> logout
					.logoutUrl("/shop/customer/logout")
					.logoutSuccessUrl("/shop/")
					.invalidateHttpSession(false)
					.deleteCookies("JSESSIONID"))
			.exceptionHandling(e -> e.accessDeniedPage("/shop/"));
		return http.build();
	}

	/**
	 * services api v0
	 *
	 * @deprecated
	 */
	@Bean
	@Order(2)
	public SecurityFilterChain servicesFilterChain(HttpSecurity http, WebUserServices userDetailsService,
			ServicesAuthenticationSuccessHandler servicesAuthenticationSuccessHandler) throws Exception {
		http
			.securityMatcher(ant("/services/**"))
			.authenticationManager(new ProviderManager(daoProvider(userDetailsService)))
			.csrf(AbstractHttpConfigurer::disable)
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(ant("/services/public/**")).permitAll()
					.requestMatchers(ant("/services/private/**")).hasRole("AUTH")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(servicesAuthenticationEntryPoint()))
			.formLogin(form -> form.successHandler(servicesAuthenticationSuccessHandler));
		return http.build();
	}

	/**
	 * api - private (admin users)
	 */
	@Bean
	@Order(5)
	public SecurityFilterChain userApiFilterChain(HttpSecurity http,
			@Qualifier("jwtAdminAuthenticationManager") AuthenticationManager authenticationManager) throws Exception {
		http
			.securityMatcher(ant(API_VERSION + "/private/**"))
			.authenticationManager(authenticationManager)
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(ant(API_VERSION + "/private/login*")).permitAll()
					.requestMatchers(ant(API_VERSION + "/private/refresh")).permitAll()
					.requestMatchers(ant(HttpMethod.OPTIONS, API_VERSION + "/private/**")).permitAll()
					.requestMatchers(ant(API_VERSION + "/private/**")).hasRole("AUTH")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(apiAdminAuthenticationEntryPoint()))
			.addFilterAfter(authenticationTokenFilter(), BasicAuthenticationFilter.class)
			.csrf(AbstractHttpConfigurer::disable);
		return http.build();
	}

	/**
	 * customer api
	 */
	@Bean
	@Order(6)
	public SecurityFilterChain customerApiFilterChain(HttpSecurity http,
			@Qualifier("jwtCustomerAuthenticationManager") AuthenticationManager authenticationManager) throws Exception {
		http
			.securityMatcher(ant(API_VERSION + "/auth/**"))
			.authenticationManager(authenticationManager)
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(ant(API_VERSION + "/auth/refresh")).permitAll()
					.requestMatchers(ant(API_VERSION + "/auth/login")).permitAll()
					.requestMatchers(ant(API_VERSION + "/auth/register")).permitAll()
					.requestMatchers(ant(HttpMethod.OPTIONS, API_VERSION + "/auth/**")).permitAll()
					.requestMatchers(ant(API_VERSION + "/auth/**")).hasRole("AUTH_CUSTOMER")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(apiCustomerAuthenticationEntryPoint()))
			.csrf(AbstractHttpConfigurer::disable)
			.addFilterAfter(authenticationTokenFilter(), BasicAuthenticationFilter.class);
		return http.build();
	}

	@Bean
	public AuthenticationEntryPoint shopAuthenticationEntryPoint() {
		return basicEntryPoint("shop-realm");
	}

	@Bean
	public AuthenticationEntryPoint servicesAuthenticationEntryPoint() {
		return basicEntryPoint("rest-customer-realm");
	}

	@Bean
	public AuthenticationEntryPoint apiAdminAuthenticationEntryPoint() {
		return basicEntryPoint("api-admin-realm");
	}

	@Bean
	public AuthenticationEntryPoint apiCustomerAuthenticationEntryPoint() {
		return basicEntryPoint("api-customer-realm");
	}

	private static AuthenticationEntryPoint basicEntryPoint(String realm) {
		BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
		entryPoint.setRealmName(realm);
		return entryPoint;
	}

	private static AntPathRequestMatcher ant(String pattern) {
		return AntPathRequestMatcher.antMatcher(pattern);
	}

	private static AntPathRequestMatcher ant(HttpMethod method, String pattern) {
		return AntPathRequestMatcher.antMatcher(method, pattern);
	}

}
