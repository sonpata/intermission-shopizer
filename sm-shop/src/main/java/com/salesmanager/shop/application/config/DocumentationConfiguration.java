package com.salesmanager.shop.application.config;

import java.util.Arrays;
import java.util.Objects;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Controller;
import org.springframework.util.ClassUtils;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * OpenAPI 3 documentation (springdoc)
 * 
 * http://localhost:8080/swagger-ui.html http://localhost:8080/v3/api-docs
 * 
 * Scanned packages and paths are configured in application.properties (springdoc.*)
 */
@Configuration
public class DocumentationConfiguration {

	private static final String JWT = "JWT";
	private static final String API_PACKAGE = "com.salesmanager.shop.store.api.";

	@Bean
	public OpenAPI shopizerOpenApi(ListableBeanFactory beanFactory) {
		documentPlainControllers(beanFactory);
		return new OpenAPI()
				.info(new Info()
						.title("Shopizer REST API")
						.description("API for Shopizer e-commerce. Contains public end points as well as private end points requiring basic authentication and remote authentication based on jwt bearer token. URL patterns containing /private/** use bearer token; those are authorized customer and administrators administration actions.")
						.version("1.0")
						.contact(new Contact().name("Shopizer").url("https://www.shopizer.com"))
						.license(new License().name("Apache 2.0").url("http://www.apache.org/licenses/LICENSE-2.0")))
				.components(new Components().addSecuritySchemes(JWT, new SecurityScheme()
						.type(SecurityScheme.Type.HTTP)
						.scheme("bearer")
						.bearerFormat(JWT)
						.name(HttpHeaders.AUTHORIZATION)))
				.addSecurityItem(new SecurityRequirement().addList(JWT));
	}

	/**
	 * Many api classes are annotated with @Controller rather than @RestController. By default springdoc leaves out
	 * their operations which do not have a @ResponseBody, such as deletes returning nothing.
	 */
	private static void documentPlainControllers(ListableBeanFactory beanFactory) {
		Class<?>[] controllers = Arrays.stream(beanFactory.getBeanNamesForAnnotation(Controller.class))
				.map(beanFactory::getType)
				.filter(Objects::nonNull)
				.map(ClassUtils::getUserClass)
				.filter(type -> type.getName().startsWith(API_PACKAGE))
				.toArray(Class<?>[]::new);
		SpringDocUtils.getConfig().addRestControllers(controllers);
	}

	/**
	 * Error responses common to all GET operations
	 */
	@Bean
	public OpenApiCustomizer commonGetResponses() {
		return openApi -> openApi.getPaths().values().stream()
				.filter(path -> path.getGet() != null)
				.map(path -> path.getGet().getResponses())
				.forEach(responses -> {
					addIfMissing(responses, "401", "Unauthorized");
					addIfMissing(responses, "403", "Forbidden");
					addIfMissing(responses, "500", "500 message");
				});
	}

	private static void addIfMissing(ApiResponses responses, String code, String description) {
		responses.computeIfAbsent(code, key -> new ApiResponse().description(description));
	}

}
