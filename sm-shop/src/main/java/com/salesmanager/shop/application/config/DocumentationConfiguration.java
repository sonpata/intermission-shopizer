package com.salesmanager.shop.application.config;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;

import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * http://localhost:8080/swagger-ui.html http://localhost:8080/v3/api-docs
 */
@Configuration
public class DocumentationConfiguration {

	private static final String JWT = "JWT";

	static {
		// springdoc skips methods without @ResponseBody in @Controller classes, some of the apis are written that way.
		// The documented packages are set in application.properties (springdoc.packages-to-scan)
		SpringDocUtils.getConfig().addRestControllers(Object.class);
	}

	@Bean
	public OpenAPI openApi() {
		return new OpenAPI()
				.info(new Info().title("Shopizer REST API")
						.description("API for Shopizer e-commerce. Contains public end points as well as private end points requiring basic authentication and remote authentication based on jwt bearer token. URL patterns containing /private/** use bearer token; those are authorized customer and administrators administration actions.")
						.version("1.0")
						.contact(new Contact().name("Shopizer").url("https://www.shopizer.com"))
						.license(new License().name("Apache 2.0").url("http://www.apache.org/licenses/LICENSE-2.0")))
				// same as before: the complete header value ("Bearer ...") is entered in Swagger UI
				.components(new Components().addSecuritySchemes(JWT,
						new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name(AUTHORIZATION)))
				.addSecurityItem(new SecurityRequirement().addList(JWT));
	}

}
