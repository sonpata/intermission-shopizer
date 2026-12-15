package com.salesmanager.test.shop.integration.category;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.salesmanager.shop.model.catalog.category.CategoryDescription;
import com.salesmanager.shop.model.catalog.category.PersistableCategory;
import com.salesmanager.shop.model.catalog.category.ReadableCategory;
import com.salesmanager.test.shop.common.ServicesTestSupport;

public class CategoryRouteIntegrationTest extends ServicesTestSupport {

	private static final String CATEGORY = "/api/v1/category/";

	@Test
	public void categoryIsFoundByIdAndByFriendlyUrl() {
		// starts with digits, but is not an id
		Long id = create("route-test", "2026-route-test");

		for (String path : new String[] { String.valueOf(id), "2026-route-test" }) {
			ResponseEntity<ReadableCategory> response = testRestTemplate.getForEntity(CATEGORY + path, ReadableCategory.class);
			assertEquals(HttpStatus.OK, response.getStatusCode(), path);
			assertEquals(id, response.getBody().getId(), path);
			assertEquals("route-test", response.getBody().getCode(), path);
		}
	}

	@Test
	public void unknownCategoryIsNotFound() {
		assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.getForEntity(CATEGORY + "999999", String.class).getStatusCode());
		assertEquals(HttpStatus.NOT_FOUND, testRestTemplate.getForEntity(CATEGORY + "no-such-category", String.class).getStatusCode());
	}

	private Long create(String code, String friendlyUrl) {
		CategoryDescription description = new CategoryDescription();
		description.setLanguage("en");
		description.setName(code);
		description.setTitle(code);
		description.setFriendlyUrl(friendlyUrl);

		PersistableCategory category = new PersistableCategory();
		category.setCode(code);
		category.setVisible(true);
		category.setDescriptions(Collections.singletonList(description));

		ResponseEntity<PersistableCategory> response = testRestTemplate.postForEntity("/api/v1/private/category",
				new HttpEntity<>(category, getHeader()), PersistableCategory.class);
		assertEquals(HttpStatus.CREATED, response.getStatusCode());
		return response.getBody().getId();
	}
}
