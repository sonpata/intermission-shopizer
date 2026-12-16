package com.salesmanager.shop.application.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

/**
 * OpenAPI 3 documentation (springdoc).
 *
 * <p>Swagger UI: http://localhost:8080/swagger-ui.html - API definition: http://localhost:8080/v3/api-docs
 */
@Configuration
public class DocumentationConfiguration {

	public static final Contact DEFAULT_CONTACT = new Contact().name("Shopizer").url("https://www.shopizer.com");

	private static final String HOST = "http://localhost:8080";

	private static final String JWT_SCHEME = "JWT";

	@Bean
	public OpenAPI openApi() {
		return new OpenAPI()
				.info(new Info().title("Shopizer REST API")
						.description("API for Shopizer e-commerce. Contains public end points as well as private end points requiring basic authentication and remote authentication based on jwt bearer token. URL patterns containing /private/** use bearer token; those are authorized customer and administrators administration actions.")
						.version("1.0").termsOfService("urn:tos").contact(DEFAULT_CONTACT)
						.license(new License().name("Apache 2.0").url("http://www.apache.org/licenses/LICENSE-2.0")))
				.addServersItem(new Server().url(HOST))
				.components(new io.swagger.v3.oas.models.Components().addSecuritySchemes(JWT_SCHEME,
						new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER)
								.name(HttpHeaders.AUTHORIZATION)))
				.addSecurityItem(new SecurityRequirement().addList(JWT_SCHEME));
	}

	/** Only the public REST API packages are documented. */
	@Bean
	public GroupedOpenApi api() {
		return GroupedOpenApi.builder().group("shopizer")
				.packagesToScan("com.salesmanager.shop.store.api.v1", "com.salesmanager.shop.store.api.v2")
				.addOpenApiCustomizer(openApi -> {
					// same global responses as documented before for GET operations
					if (openApi.getPaths() == null) {
						return;
					}
					openApi.getPaths().values().stream().map(PathItem::getGet).filter(java.util.Objects::nonNull)
							.forEach(DocumentationConfiguration::addGlobalGetResponses);
				}).build();
	}

	private static void addGlobalGetResponses(Operation get) {
		get.getResponses().addApiResponse("500", new ApiResponse().description("500 message"));
		get.getResponses().addApiResponse("403", new ApiResponse().description("Forbidden"));
		get.getResponses().addApiResponse("401", new ApiResponse().description("Unauthorized"));
	}

}
