package com.salesmanager.shop.application.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/**
 * Method security (Spring Security 6): @PreAuthorize / @PostAuthorize,
 * @Secured and JSR-250 annotations.
 */
@Configuration
@EnableMethodSecurity(
  prePostEnabled = true,
  securedEnabled = true,
  jsr250Enabled = true)
public class MethodSecurityConfig {

}
