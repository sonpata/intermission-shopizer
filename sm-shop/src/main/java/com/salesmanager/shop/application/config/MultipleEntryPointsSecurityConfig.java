package com.salesmanager.shop.application.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.ProviderNotFoundException;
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
import com.salesmanager.shop.store.security.services.CredentialsService;
import com.salesmanager.shop.store.security.services.CredentialsServiceImpl;

/**
 * Main entry point for security - admin - customer - auth - private - services
 * 
 * One {@link SecurityFilterChain} per entry point; the first chain (by order) whose matcher accepts
 * the request is used. Requests no chain accepts are not secured (public api, actuator, api docs).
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
		return web -> web.ignoring().requestMatchers(
				"/", 
				"/error", 
				"/resources/**", 
				"/static/**", 
				"/services/public/**");
	}

	/**
	 * Spring Security wants a single primary manager when several are declared. Each entry point has its
	 * own one, to be injected by {@code @Qualifier}; an unqualified injection gets this one, which rejects
	 * everything instead of checking credentials against the wrong user base.
	 */
	@Bean
	@Primary
	public AuthenticationManager rejectingAuthenticationManager() {
		return authentication -> {
			throw new ProviderNotFoundException("No AuthenticationManager selected, use @Qualifier");
		};
	}

	private static DaoAuthenticationProvider daoProvider(UserDetailsService userDetailsService,
			PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return provider;
	}

	private static AuthenticationEntryPoint basicEntryPoint(String realm) {
		BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
		entryPoint.setRealmName(realm);
		return entryPoint;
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
		public AuthenticationManager customerAuthenticationManager(UserDetailsService customerDetailsService,
				PasswordEncoder passwordEncoder) {
			return new ProviderManager(daoProvider(customerDetailsService, passwordEncoder));
		}

		@Bean
		@Order(1)
		public SecurityFilterChain customerFilterChain(HttpSecurity http,
				@Qualifier("customerAuthenticationManager") AuthenticationManager customerAuthenticationManager) throws Exception {
			http
				.securityMatcher("/shop/**")
				.authenticationManager(customerAuthenticationManager)
				.csrf(AbstractHttpConfigurer::disable)
				// customer pages are all public, only the rest api is protected
				.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
				.httpBasic(basic -> basic.authenticationEntryPoint(shopAuthenticationEntryPoint()))
				.logout(logout -> logout
					.logoutUrl("/shop/customer/logout")
					.logoutSuccessUrl("/shop/")
					.deleteCookies("JSESSIONID")
					.invalidateHttpSession(false))
				.exceptionHandling(ex -> ex.accessDeniedPage("/shop/"));
			return http.build();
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
			http
				.securityMatcher("/services/**")
				.authenticationManager(new ProviderManager(daoProvider(userDetailsService, passwordEncoder)))
				.csrf(AbstractHttpConfigurer::disable)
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
		public AuthenticationManager jwtAdminAuthenticationManager(UserDetailsService jwtAdminDetailsService,
				PasswordEncoder passwordEncoder) {
			return new ProviderManager(daoProvider(jwtAdminDetailsService, passwordEncoder));
		}

		/**
		 * Admin user api
		 */
		@Bean
		@Order(5)
		public SecurityFilterChain adminApiFilterChain(HttpSecurity http,
				@Qualifier("jwtAdminAuthenticationManager") AuthenticationManager jwtAdminAuthenticationManager,
				AuthenticationTokenFilter authenticationTokenFilter) throws Exception {
			http
				.securityMatcher(API_VERSION + "/private/**")
				.authenticationManager(jwtAdminAuthenticationManager)
				.csrf(AbstractHttpConfigurer::disable)
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(API_VERSION + "/private/login*").permitAll()
					.requestMatchers(API_VERSION + "/private/refresh").permitAll()
					.requestMatchers(HttpMethod.OPTIONS, API_VERSION + "/private/**").permitAll()
					.anyRequest().hasRole("AUTH"))
				.httpBasic(basic -> basic.authenticationEntryPoint(apiAdminAuthenticationEntryPoint()))
				.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class);
			return http.build();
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
		public AuthenticationManager jwtCustomerAuthenticationManager(UserDetailsService jwtCustomerDetailsService,
				PasswordEncoder passwordEncoder) {
			return new ProviderManager(daoProvider(jwtCustomerDetailsService, passwordEncoder));
		}

		@Bean
		@Order(6)
		public SecurityFilterChain customerApiFilterChain(HttpSecurity http,
				@Qualifier("jwtCustomerAuthenticationManager") AuthenticationManager jwtCustomerAuthenticationManager,
				AuthenticationTokenFilter authenticationTokenFilter) throws Exception {
			http
				.securityMatcher(API_VERSION + "/auth/**")
				.authenticationManager(jwtCustomerAuthenticationManager)
				.csrf(AbstractHttpConfigurer::disable)
				.authorizeHttpRequests(auth -> auth
					.requestMatchers(API_VERSION + "/auth/refresh").permitAll()
					.requestMatchers(API_VERSION + "/auth/login").permitAll()
					.requestMatchers(API_VERSION + "/auth/register").permitAll()
					.requestMatchers(HttpMethod.OPTIONS, API_VERSION + "/auth/**").permitAll()
					.anyRequest().hasRole("AUTH_CUSTOMER"))
				.httpBasic(basic -> basic.authenticationEntryPoint(apiCustomerAuthenticationEntryPoint()))
				.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class);
			return http.build();
		}
		
		@Bean
		public AuthenticationEntryPoint apiCustomerAuthenticationEntryPoint() {
			return basicEntryPoint("api-customer-realm");
		}

	}

}
