package com.salesmanager.shop.application.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * OpenAPI documentation (springdoc).
 *
 * UI: http://localhost:8080/swagger-ui.html - document: http://localhost:8080/v3/api-docs
 */
@Configuration
public class DocumentationConfiguration {

	private static final String JWT = "JWT";

	@Bean
	public OpenAPI shopizerOpenApi() {
		return new OpenAPI()
				.info(new Info().title("Shopizer REST API")
						.description("API for Shopizer e-commerce. Contains public end points as well as private end points "
								+ "requiring basic authentication and remote authentication based on jwt bearer token. "
								+ "URL patterns containing /private/** use bearer token; those are authorized customer "
								+ "and administrators administration actions.")
						.version("1.0")
						.contact(new Contact().name("Shopizer").url("https://www.shopizer.com"))
						.license(new License().name("Apache 2.0").url("http://www.apache.org/licenses/LICENSE-2.0")))
				// the header value is "Bearer <token>", sent as is
				.components(new Components().addSecuritySchemes(JWT, new SecurityScheme()
						.type(SecurityScheme.Type.APIKEY)
						.in(SecurityScheme.In.HEADER)
						.name(HttpHeaders.AUTHORIZATION)))
				.addSecurityItem(new SecurityRequirement().addList(JWT));
	}

}
