package com.salesmanager.shop.application.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;
import org.springframework.web.filter.UrlHandlerFilter;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;


@Configuration
public class WebConfig implements WebMvcConfigurer {
	
	
    @Autowired
    private MerchantStoreArgumentResolver merchantStoreArgumentResolver;
    
    @Autowired
    private LanguageArgumentResolver languageArgumentResolver;

	
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> argumentResolvers) {
        argumentResolvers.add(merchantStoreArgumentResolver);
        argumentResolvers.add(languageArgumentResolver);
    }

    /**
     * Spring Framework 6 no longer matches a request with a trailing slash
     * ("/api/v1/cart/") to a mapping without it ("/api/v1/cart"). Keep the
     * previous URL contract for API clients by stripping the trailing slash
     * before Spring Security and Spring MVC see the request.
     */
    @Bean
    public FilterRegistrationBean<UrlHandlerFilter> trailingSlashFilter() {
        FilterRegistrationBean<UrlHandlerFilter> registration = new FilterRegistrationBean<>(
                UrlHandlerFilter.trailingSlashHandler("/**").wrapRequest().build());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    /**
     * Bean Validation is not active in Shopizer: only the jakarta.validation API
     * is on the classpath, without a provider, exactly as before the Spring Boot 3
     * upgrade (Spring 5 then silently skipped @Valid). Spring 6.1+ built-in method
     * validation fails hard in that situation, so an explicit no-op validator
     * preserves the previous behaviour. To enable validation, add
     * spring-boot-starter-validation and remove this method.
     */
    @Override
    public Validator getValidator() {
        return NO_OP_VALIDATOR;
    }

    private static final Validator NO_OP_VALIDATOR = new Validator() {
        @Override
        public boolean supports(Class<?> clazz) {
            return true;
        }

        @Override
        public void validate(Object target, Errors errors) {
            // validation intentionally disabled, see getValidator()
        }
    };
    

}
