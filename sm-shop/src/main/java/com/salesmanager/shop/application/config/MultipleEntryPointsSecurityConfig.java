package com.salesmanager.shop.application.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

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
 * <p>One {@link SecurityFilterChain} per entry point (the chains are evaluated in {@link Order}
 * order, the first chain whose security matcher matches the request handles it). Each chain uses
 * its own {@link AuthenticationManager}.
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
	 * Paths that bypass the security filter chains entirely.
	 */
	@Bean
	public WebSecurityCustomizer webSecurityCustomizer() {
		return web -> web.ignoring().requestMatchers(
				path("/"),
				path("/error"),
				path("/resources/**"),
				path("/static/**"),
				path("/services/public/**"),
				path("/swagger-ui.html"));
	}

	/**
	 * Global (default) authentication manager. Spring Security requires exactly one primary
	 * {@link AuthenticationManager} when several are declared. Every filter chain below configures
	 * its own manager explicitly, so nothing is ever authenticated through this one.
	 */
	@Bean
	@Primary
	public AuthenticationManager authenticationManager() {
		return authentication -> {
			throw new ProviderNotFoundException(
					"No global authentication manager: each security filter chain has its own");
		};
	}

	/**
	 * shop / customer
	 * 
	 * @author dur9213
	 *
	 */
	@Bean("customerAuthenticationManager")
	public AuthenticationManager customerAuthenticationManager(UserDetailsService customerDetailsService,
			PasswordEncoder passwordEncoder) {
		return daoAuthenticationManager(customerDetailsService, passwordEncoder);
	}

	@Bean
	@Order(1)
	public SecurityFilterChain shopSecurityFilterChain(HttpSecurity http,
			@Qualifier("customerAuthenticationManager") AuthenticationManager customerAuthenticationManager)
			throws Exception {
		http
			.securityMatcher(path("/shop/**"))
			.authenticationManager(customerAuthenticationManager)
			.csrf(csrf -> csrf.disable())
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(path("/shop/")).permitAll()
					.requestMatchers(path("/shop/**")).permitAll()
					.requestMatchers(path("/shop/customer/logon*")).permitAll()
					.requestMatchers(path("/shop/customer/registration*")).permitAll()
					.requestMatchers(path("/shop/customer/logout*")).permitAll()
					.requestMatchers(path("/shop/customer/customLogon*")).permitAll()
					.requestMatchers(path("/shop/customer/denied*")).permitAll()
					.requestMatchers(path("/shop/customer/**")).hasRole("AUTH_CUSTOMER")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(shopAuthenticationEntryPoint()))
			.logout(logout -> logout
					.logoutUrl("/shop/customer/logout")
					.logoutSuccessUrl("/shop/")
					.deleteCookies("JSESSIONID")
					.invalidateHttpSession(false))
			.exceptionHandling(exceptions -> exceptions.accessDeniedPage("/shop/"));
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
	 *
	 */
	@Bean
	@Order(2)
	public SecurityFilterChain servicesApiSecurityFilterChain(HttpSecurity http, WebUserServices userDetailsService,
			PasswordEncoder passwordEncoder, ServicesAuthenticationSuccessHandler servicesAuthenticationSuccessHandler)
			throws Exception {
		http
			.securityMatcher(path("/services/**"))
			.authenticationManager(daoAuthenticationManager(userDetailsService, passwordEncoder))
			.csrf(csrf -> csrf.disable())
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(path("/services/public/**")).permitAll()
					.requestMatchers(path("/services/private/**")).hasRole("AUTH")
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
	 * admin
	 * 
	 * @author dur9213
	 *
	 */
	/**
	 * (disabled, kept for reference - it was written against the removed WebSecurityConfigurerAdapter)
	@Configuration
	@Order(3)
	public static class AdminConfigurationAdapter extends WebSecurityConfigurerAdapter {

		@Autowired
		private WebUserServices userDetailsService;

		@Autowired
		private UserAuthenticationSuccessHandler userAuthenticationSuccessHandler;

		public AdminConfigurationAdapter() {
			super();
		}

		@Override
		public void configure(AuthenticationManagerBuilder auth) throws Exception {
			auth.userDetailsService(userDetailsService);
		}
		
		@Override
		public void configure(WebSecurity web) {
		}

		@Override
		protected void configure(HttpSecurity http) throws Exception {
			http
			.antMatcher("/admin/**")
					.authorizeRequests()
					.antMatchers("/admin/logon*").permitAll()
					.antMatchers("/admin/resources/**").permitAll()
					.antMatchers("/admin/layout/**").permitAll()
					.antMatchers("/admin/denied*").permitAll()
					.antMatchers("/admin/unauthorized*").permitAll()
					.antMatchers("/admin/users/resetPassword*").permitAll()
					.antMatchers("/admin/").hasRole("AUTH")
					.antMatchers("/admin/**").hasRole("AUTH")
					.antMatchers("/admin/**").hasRole("AUTH")
					.antMatchers("/admin/users/resetPasswordSecurityQtn*").permitAll()
					.anyRequest()
					.authenticated()
					.and()
					.httpBasic()
					.authenticationEntryPoint(adminAuthenticationEntryPoint())
					.and()
					.formLogin().usernameParameter("username").passwordParameter("password")
					.loginPage("/admin/logon.html")
					.loginProcessingUrl("/admin/performUserLogin")
					.successHandler(userAuthenticationSuccessHandler)
					.failureUrl("/admin/logon.html?login_error=true")
					.and()
					.csrf().disable()
					.logout().logoutUrl("/admin/logout").logoutSuccessUrl("/admin/home.html")
					.invalidateHttpSession(true).and().exceptionHandling().accessDeniedPage("/admin/denied.html");
			

		}

		@Bean
		public AuthenticationEntryPoint adminAuthenticationEntryPoint() {
			BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
			entryPoint.setRealmName("admin-realm");
			return entryPoint;
		}

	}
	**/

	/**
	 * api - private
	 * 
	 * @author dur9213
	 *
	 */
	@Bean("jwtAdminAuthenticationManager")
	public AuthenticationManager jwtAdminAuthenticationManager(JWTAdminServicesImpl jwtUserDetailsService,
			PasswordEncoder passwordEncoder) {
		// same providers (and order) as before: user details (dao) first, then the custom jwt admin provider
		return new ProviderManager(daoAuthenticationProvider(jwtUserDetailsService, passwordEncoder),
				jwtAdminAuthenticationProvider(jwtUserDetailsService));
	}

	@Bean
	@Order(5)
	public SecurityFilterChain userApiSecurityFilterChain(HttpSecurity http,
			@Qualifier("jwtAdminAuthenticationManager") AuthenticationManager jwtAdminAuthenticationManager,
			AuthenticationTokenFilter authenticationTokenFilter) throws Exception {
		/**
		 * Admin user api
		 */
		http
			.securityMatcher(path(API_VERSION + "/private/**"))
			.authenticationManager(jwtAdminAuthenticationManager)
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(path(API_VERSION + "/private/login*")).permitAll()
					.requestMatchers(path(API_VERSION + "/private/refresh")).permitAll()
					.requestMatchers(path(HttpMethod.OPTIONS, API_VERSION + "/private/**")).permitAll()
					.requestMatchers(path(API_VERSION + "/private/**")).hasRole("AUTH")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(apiAdminAuthenticationEntryPoint()))
			.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class)
			.csrf(csrf -> csrf.disable());
		return http.build();
	}

	@Bean
	public AuthenticationProvider jwtAdminAuthenticationProvider(UserDetailsService jwtUserDetailsService) {
		JWTAdminAuthenticationProvider provider = new JWTAdminAuthenticationProvider();
		provider.setUserDetailsService(jwtUserDetailsService);
		return provider;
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
	 *
	 */
	@Bean("jwtCustomerAuthenticationManager")
	public AuthenticationManager jwtCustomerAuthenticationManager(UserDetailsService jwtCustomerDetailsService,
			PasswordEncoder passwordEncoder) {
		return daoAuthenticationManager(jwtCustomerDetailsService, passwordEncoder);
	}

	@Bean
	@Order(6)
	public SecurityFilterChain customerApiSecurityFilterChain(HttpSecurity http,
			@Qualifier("jwtCustomerAuthenticationManager") AuthenticationManager jwtCustomerAuthenticationManager,
			AuthenticationTokenFilter authenticationTokenFilter) throws Exception {
		http
			.securityMatcher(path(API_VERSION + "/auth/**"))
			.authenticationManager(jwtCustomerAuthenticationManager)
			.authorizeHttpRequests(auth -> auth
					.requestMatchers(path(API_VERSION + "/auth/refresh")).permitAll()
					.requestMatchers(path(API_VERSION + "/auth/login")).permitAll()
					.requestMatchers(path(API_VERSION + "/auth/register")).permitAll()
					.requestMatchers(path(HttpMethod.OPTIONS, API_VERSION + "/auth/**")).permitAll()
					.requestMatchers(path(API_VERSION + "/auth/**")).hasRole("AUTH_CUSTOMER")
					.anyRequest().authenticated())
			.httpBasic(basic -> basic.authenticationEntryPoint(apiCustomerAuthenticationEntryPoint()))
			.csrf(csrf -> csrf.disable())
			.addFilterAfter(authenticationTokenFilter, BasicAuthenticationFilter.class);
		return http.build();
	}

	@Bean
	public AuthenticationProvider jwtCustomerAuthenticationProvider(UserDetailsService jwtCustomerDetailsService) {
		JWTCustomerAuthenticationProvider provider = new JWTCustomerAuthenticationProvider();
		provider.setUserDetailsService(jwtCustomerDetailsService);
		return provider;
	}

	@Bean
	public AuthenticationEntryPoint apiCustomerAuthenticationEntryPoint() {
		BasicAuthenticationEntryPoint entryPoint = new BasicAuthenticationEntryPoint();
		entryPoint.setRealmName("api-customer-realm");
		return entryPoint;
	}

	private static DaoAuthenticationProvider daoAuthenticationProvider(UserDetailsService userDetailsService,
			PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return provider;
	}

	private static AuthenticationManager daoAuthenticationManager(UserDetailsService userDetailsService,
			PasswordEncoder passwordEncoder) {
		return new ProviderManager(daoAuthenticationProvider(userDetailsService, passwordEncoder));
	}

	/** Ant style path pattern (same matching semantics as the former antMatchers). */
	private static RequestMatcher path(String pattern) {
		return PathPatternRequestMatcher.withDefaults().matcher(pattern);
	}

	private static RequestMatcher path(HttpMethod method, String pattern) {
		return PathPatternRequestMatcher.withDefaults().matcher(method, pattern);
	}

}
