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
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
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

	/**
	 * Resources served without any security filter
	 */
	@Bean
	public WebSecurityCustomizer webSecurityCustomizer() {
		return web -> web.ignoring().requestMatchers(
				"/", 
				"/error", 
				"/resources/**", 
				"/static/**", 
				"/services/public/**",
				"/swagger-ui.html");
	}

	private static AuthenticationEntryPoint basicEntryPoint(String realm) {
		BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
		entryPoint.setRealmName(realm);
		return entryPoint;
	}

	private static DaoAuthenticationProvider daoProvider(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return provider;
	}

	/**
	 * Stores the authentication in the http session and renews the session id on login, for every way to
	 * authenticate (token, basic, form). This was the default before Spring Security 6, api clients can rely on it.
	 */
	private static HttpSecurity keepAuthenticationInSession(HttpSecurity http) throws Exception {
		return http
				.securityContext(context -> context.requireExplicitSave(false))
				.sessionManagement(session -> session.requireExplicitAuthenticationStrategy(false));
	}

	/**
	 * shop / customer
	 * 
	 * @author dur9213
	 *
	 */
	@Configuration
	public static class CustomerConfigurationAdapter {

		@Bean("customerAuthenticationManager")
		public AuthenticationManager customerAuthenticationManager(
				@Qualifier("customerDetailsService") UserDetailsService customerDetailsService,
				PasswordEncoder passwordEncoder) {
			return new ProviderManager(daoProvider(customerDetailsService, passwordEncoder));
		}

		@Bean
		@Order(1)
		public SecurityFilterChain shopFilterChain(HttpSecurity http,
				@Qualifier("customerAuthenticationManager") AuthenticationManager authenticationManager) throws Exception {
			return keepAuthenticationInSession(http)
					.securityMatcher("/shop/**")
					.authenticationManager(authenticationManager)
					.csrf(AbstractHttpConfigurer::disable)
					// everything below /shop is public (it always was: the first matching rule wins)
					.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
					.httpBasic(basic -> basic.authenticationEntryPoint(shopAuthenticationEntryPoint()))
					.logout(logout -> logout
							.logoutUrl("/shop/customer/logout")
							.logoutSuccessUrl("/shop/")
							.deleteCookies("JSESSIONID")
							.invalidateHttpSession(false))
					.exceptionHandling(ex -> ex.accessDeniedPage("/shop/"))
					.build();
		}

		@Bean
		public AuthenticationEntryPoint shopAuthenticationEntryPoint() {
			return basicEntryPoint("shop-realm");
		}

	}

	/**
	 * services api v0
	 * 
	 * @author dur9213
	 * @deprecated
	 *
	 */
	@Configuration
	public static class ServicesApiConfigurationAdapter {

		@Bean
		@Order(2)
		public SecurityFilterChain servicesFilterChain(HttpSecurity http, WebUserServices userDetailsService,
				PasswordEncoder passwordEncoder,
				ServicesAuthenticationSuccessHandler servicesAuthenticationSuccessHandler) throws Exception {
			return keepAuthenticationInSession(http)
					.securityMatcher("/services/**")
					.authenticationManager(new ProviderManager(daoProvider(userDetailsService, passwordEncoder)))
					.csrf(AbstractHttpConfigurer::disable)
					.authorizeHttpRequests(auth -> auth
							.requestMatchers("/services/public/**").permitAll()
							.requestMatchers("/services/private/**").hasRole("AUTH")
							.anyRequest().authenticated())
					.httpBasic(basic -> basic.authenticationEntryPoint(servicesAuthenticationEntryPoint()))
					.formLogin(form -> form.successHandler(servicesAuthenticationSuccessHandler))
					.build();
		}

		@Bean
		public AuthenticationEntryPoint servicesAuthenticationEntryPoint() {
			return basicEntryPoint("rest-customer-realm");
		}

	}

	/**
	 * api - private
	 * 
	 * @author dur9213
	 *
	 */
	@Configuration
	public static class UserApiConfigurationAdapter {

		@Bean("jwtAdminAuthenticationManager")
		public AuthenticationManager jwtAdminAuthenticationManager(JWTAdminServicesImpl jwtUserDetailsService,
				PasswordEncoder passwordEncoder) {
			return new ProviderManager(
					daoProvider(jwtUserDetailsService, passwordEncoder),
					jwtAdminAuthenticationProvider(jwtUserDetailsService));
		}

		/**
		 * Admin user api
		 */
		@Bean
		@Order(5)
		public SecurityFilterChain adminApiFilterChain(HttpSecurity http,
				@Qualifier("jwtAdminAuthenticationManager") AuthenticationManager authenticationManager,
				AuthenticationTokenFilter authenticationTokenFilter) throws Exception {
			return keepAuthenticationInSession(http)
					.securityMatcher(API_VERSION + "/private/**")
					.authenticationManager(authenticationManager)
					.authorizeHttpRequests(auth -> auth
							.requestMatchers(API_VERSION + "/private/login*").permitAll()
							.requestMatchers(API_VERSION + "/private/refresh").permitAll()
							.requestMatchers(HttpMethod.OPTIONS, API_VERSION + "/private/**").permitAll()
							.requestMatchers(API_VERSION + "/private/**").hasRole("AUTH")
							.anyRequest().authenticated())
					.httpBasic(basic -> basic.authenticationEntryPoint(apiAdminAuthenticationEntryPoint()))
					.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class)
					.csrf(AbstractHttpConfigurer::disable)
					.build();
		}

		/**
		 * Has to stay the only AuthenticationProvider bean: Spring Security builds its global AuthenticationManager
		 * from it. Without it, the lookup fails on the three AuthenticationManager beans of this class.
		 */
		@Bean
		public JWTAdminAuthenticationProvider jwtAdminAuthenticationProvider(JWTAdminServicesImpl jwtUserDetailsService) {
			JWTAdminAuthenticationProvider provider = new JWTAdminAuthenticationProvider();
			provider.setUserDetailsService(jwtUserDetailsService);
			return provider;
		}

		@Bean
		public AuthenticationEntryPoint apiAdminAuthenticationEntryPoint() {
			return basicEntryPoint("api-admin-realm");
		}

	}

	/**
	 * customer api
	 * 
	 * @author dur9213
	 *
	 */
	@Configuration
	public static class CustomeApiConfigurationAdapter {

		@Bean("jwtCustomerAuthenticationManager")
		public AuthenticationManager jwtCustomerAuthenticationManager(
				@Qualifier("jwtCustomerDetailsService") UserDetailsService jwtCustomerDetailsService,
				PasswordEncoder passwordEncoder) {
			return new ProviderManager(daoProvider(jwtCustomerDetailsService, passwordEncoder));
		}

		@Bean
		@Order(6)
		public SecurityFilterChain customerApiFilterChain(HttpSecurity http,
				@Qualifier("jwtCustomerAuthenticationManager") AuthenticationManager authenticationManager,
				AuthenticationTokenFilter authenticationTokenFilter) throws Exception {
			return keepAuthenticationInSession(http)
					.securityMatcher(API_VERSION + "/auth/**")
					.authenticationManager(authenticationManager)
					.authorizeHttpRequests(auth -> auth
							.requestMatchers(API_VERSION + "/auth/refresh").permitAll()
							.requestMatchers(API_VERSION + "/auth/login").permitAll()
							.requestMatchers(API_VERSION + "/auth/register").permitAll()
							.requestMatchers(HttpMethod.OPTIONS, API_VERSION + "/auth/**").permitAll()
							.requestMatchers(API_VERSION + "/auth/**").hasRole("AUTH_CUSTOMER")
							.anyRequest().authenticated())
					.httpBasic(basic -> basic.authenticationEntryPoint(apiCustomerAuthenticationEntryPoint()))
					.csrf(AbstractHttpConfigurer::disable)
					.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class)
					.build();
		}

		@Bean
		public AuthenticationEntryPoint apiCustomerAuthenticationEntryPoint() {
			return basicEntryPoint("api-customer-realm");
		}

	}

}
