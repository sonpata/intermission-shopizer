package com.salesmanager.shop.application.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.builders.WebSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.web.SecurityFilterChain;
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
import com.salesmanager.shop.store.security.services.CredentialsService;
import com.salesmanager.shop.store.security.services.CredentialsServiceImpl;

/**
 * Main entry point for security - admin - customer - auth - private - services
 *
 * Spring Security 6: each former WebSecurityConfigurerAdapter is now a
 * SecurityFilterChain bean, ordered as before.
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
		return (WebSecurity web) -> {
			web.ignoring().requestMatchers("/");
			web.ignoring().requestMatchers("/error");
			web.ignoring().requestMatchers("/resources/**");
			web.ignoring().requestMatchers("/static/**");
			web.ignoring().requestMatchers("/services/public/**");
			web.ignoring().requestMatchers("/swagger-ui.html");
			web.ignoring().requestMatchers("/swagger-ui/**");
			web.ignoring().requestMatchers("/v3/api-docs/**");
		};
	}

	/**
	 * Default manager (used by Spring Security when a chain does not set its own).
	 * It is the customer manager; the APIs and facade select theirs by qualifier.
	 */
	@Bean
	@Primary
	public AuthenticationManager authenticationManager(@Qualifier("customerDetailsService") UserDetailsService customerDetailsService) {
		return new ProviderManager(daoProvider(customerDetailsService));
	}

	/*
	 * Named authentication managers, injected by name in the facades and APIs
	 */
	@Bean("customerAuthenticationManager")
	public AuthenticationManager customerAuthenticationManager(@Qualifier("customerDetailsService") UserDetailsService customerDetailsService) {
		return new ProviderManager(daoProvider(customerDetailsService));
	}

	@Bean("jwtAdminAuthenticationManager")
	public AuthenticationManager jwtAdminAuthenticationManager(JWTAdminServicesImpl jwtUserDetailsService) {
		return new ProviderManager(daoProvider(jwtUserDetailsService), adminJwtProvider(jwtUserDetailsService));
	}

	@Bean("jwtCustomerAuthenticationManager")
	public AuthenticationManager jwtCustomerAuthenticationManager(@Qualifier("jwtCustomerDetailsService") UserDetailsService jwtCustomerDetailsService) {
		return new ProviderManager(daoProvider(jwtCustomerDetailsService));
	}

	/**
	 * shop / customer
	 */
	@Bean
	@Order(1)
	public SecurityFilterChain customerSecurityFilterChain(HttpSecurity http,
			@Qualifier("customerDetailsService") UserDetailsService customerDetailsService) throws Exception {
		http
			.securityMatcher("/shop/**")
			.authenticationProvider(daoProvider(customerDetailsService))
			.csrf(csrf -> csrf.disable())
			.authorizeHttpRequests(auth -> auth
					.requestMatchers("/shop/", "/shop/**").permitAll()
					.requestMatchers("/shop/customer/logon*").permitAll()
					.requestMatchers("/shop/customer/registration*").permitAll()
					.requestMatchers("/shop/customer/logout*").permitAll()
					.requestMatchers("/shop/customer/customLogon*").permitAll()
					.requestMatchers("/shop/customer/denied*").permitAll()
					.requestMatchers("/shop/customer/**").hasRole("AUTH_CUSTOMER")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(shopAuthenticationEntryPoint()))
			.logout(logout -> logout
					.logoutUrl("/shop/customer/logout")
					.logoutSuccessUrl("/shop/")
					.invalidateHttpSession(false)
					.deleteCookies("JSESSIONID"))
			.exceptionHandling(ex -> ex.accessDeniedPage("/shop/"));

		return http.build();
	}

	@Bean
	public AuthenticationEntryPoint shopAuthenticationEntryPoint() {
		BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
		entryPoint.setRealmName("shop-realm");
		return entryPoint;
	}

	/**
	 * services api v0
	 *
	 * @author dur9213
	 * @deprecated
	 */
	@Bean
	@Order(2)
	public SecurityFilterChain servicesSecurityFilterChain(HttpSecurity http,
			WebUserServices userDetailsService,
			ServicesAuthenticationSuccessHandler servicesAuthenticationSuccessHandler) throws Exception {
		http
			.securityMatcher("/services/**")
			.authenticationProvider(daoProvider(userDetailsService))
			.csrf(csrf -> csrf.disable())
			.authorizeHttpRequests(auth -> auth
					.requestMatchers("/services/public/**").permitAll()
					.requestMatchers("/services/private/**").hasRole("AUTH")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(servicesAuthenticationEntryPoint()))
			.formLogin(form -> form.successHandler(servicesAuthenticationSuccessHandler));

		return http.build();
	}

	@Bean
	public AuthenticationEntryPoint servicesAuthenticationEntryPoint() {
		BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
		entryPoint.setRealmName("rest-customer-realm");
		return entryPoint;
	}

	/**
	 * api - private
	 *
	 * @author dur9213
	 */
	@Bean
	@Order(5)
	public SecurityFilterChain userApiSecurityFilterChain(HttpSecurity http,
			AuthenticationTokenFilter authenticationTokenFilter,
			JWTAdminServicesImpl jwtUserDetailsService) throws Exception {
		http
			.securityMatcher(API_VERSION + "/private/**")
			.authenticationProvider(daoProvider(jwtUserDetailsService))
			.authenticationProvider(adminJwtProvider(jwtUserDetailsService))
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(API_VERSION + "/private/login*").permitAll()
					.requestMatchers(API_VERSION + "/private/refresh").permitAll()
					.requestMatchers(HttpMethod.OPTIONS, API_VERSION + "/private/**").permitAll()
					.requestMatchers(API_VERSION + "/private/**").hasRole("AUTH")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(apiAdminAuthenticationEntryPoint()))
			.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class)
			.csrf(csrf -> csrf.disable());

		return http.build();
	}

	@Bean
	public AuthenticationEntryPoint apiAdminAuthenticationEntryPoint() {
		BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
		entryPoint.setRealmName("api-admin-realm");
		return entryPoint;
	}

	/**
	 * customer api
	 *
	 * @author dur9213
	 */
	@Bean
	@Order(6)
	public SecurityFilterChain customerApiSecurityFilterChain(HttpSecurity http,
			AuthenticationTokenFilter authenticationTokenFilter,
			@Qualifier("jwtCustomerDetailsService") UserDetailsService jwtCustomerDetailsService) throws Exception {
		http
			.securityMatcher(API_VERSION + "/auth/**")
			.authenticationProvider(daoProvider(jwtCustomerDetailsService))
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(API_VERSION + "/auth/refresh").permitAll()
					.requestMatchers(API_VERSION + "/auth/login").permitAll()
					.requestMatchers(API_VERSION + "/auth/register").permitAll()
					.requestMatchers(HttpMethod.OPTIONS, API_VERSION + "/auth/**").permitAll()
					.requestMatchers(API_VERSION + "/auth/**").hasRole("AUTH_CUSTOMER")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(apiCustomerAuthenticationEntryPoint()))
			.csrf(csrf -> csrf.disable())
			.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class);

		return http.build();
	}

	@Bean
	public AuthenticationEntryPoint apiCustomerAuthenticationEntryPoint() {
		BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
		entryPoint.setRealmName("api-customer-realm");
		return entryPoint;
	}

	private DaoAuthenticationProvider daoProvider(UserDetailsService userDetailsService) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder());
		return provider;
	}

	private AuthenticationProvider adminJwtProvider(UserDetailsService userDetailsService) {
		JWTAdminAuthenticationProvider provider = new JWTAdminAuthenticationProvider();
		provider.setUserDetailsService(userDetailsService);
		return provider;
	}

}
