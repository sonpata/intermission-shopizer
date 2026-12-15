package com.salesmanager.core.business.configuration;

import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.context.annotation.Configuration;

import com.shopizer.modules.shipping.canadapost.autoconfigure.CanadaPostAutoConfiguration;
import com.shopizer.search.autoconfigure.SearchAutoConfiguration;

/**
 * The Shopizer starters were built for Spring Boot 2 and register their auto-configuration in spring.factories.
 * Spring Boot 3 only reads META-INF/spring/*.imports, so without this class they are ignored silently.
 */
@Configuration
@ImportAutoConfiguration({ CanadaPostAutoConfiguration.class, SearchAutoConfiguration.class })
public class ShopizerStartersConfiguration {

}
