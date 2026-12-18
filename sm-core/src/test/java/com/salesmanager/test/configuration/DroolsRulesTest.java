package com.salesmanager.test.configuration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.text.SimpleDateFormat;

import org.junit.Test;
import org.kie.api.runtime.KieSession;
import org.kie.internal.io.ResourceFactory;

import com.salesmanager.core.business.configuration.DroolsBeanFactory;
import com.salesmanager.core.business.modules.integration.shipping.impl.DecisionResponse;
import com.salesmanager.core.business.modules.integration.shipping.impl.ShippingInputParameters;
import com.salesmanager.core.business.modules.order.total.OrderTotalInputParameters;
import com.salesmanager.core.business.modules.order.total.OrderTotalResponse;

/**
 * Compiles and fires the rules, which depends on the combination of Drools and Java versions
 */
public class DroolsRulesTest {

	private static final String RULES = "com/salesmanager/drools/rules/";

	private final DroolsBeanFactory droolsBeanFactory = new DroolsBeanFactory();

	@Test
	public void promoCode() throws Exception {
		assertEquals(Double.valueOf(0.10), discount("Test1234", "2025-01-01"));
		assertNull(discount("Test1234", "2025-11-01"));
		assertNull(discount("other", "2025-01-01"));
	}

	@Test
	public void priceByDistance() {
		assertEquals("140", price(1000));
		assertNull(price(4000));
		// both rules match, the last one wins
		assertEquals("140", price(100));
	}

	@Test
	public void shippingDecision() {
		assertEquals("canadapost", module(10, 10, "CA", "ON"));
		assertEquals("priceByDistance", module(70, 10, "CA", "QC"));
		assertNull(module(70, 10, "CA", "ON"));
		assertNull(module(10, 10, "US", "NY"));
	}

	private Double discount(String promoCode, String date) throws Exception {
		OrderTotalInputParameters input = new OrderTotalInputParameters();
		input.setPromoCode(promoCode);
		input.setDate(new SimpleDateFormat("yyyy-MM-dd").parse(date));
		OrderTotalResponse response = new OrderTotalResponse();
		fire("PromoCoupon.drl", input, "total", response);
		return response.getDiscount();
	}

	private String price(long distance) {
		ShippingInputParameters input = new ShippingInputParameters();
		input.setDistance(distance);
		DecisionResponse response = new DecisionResponse();
		fire("PriceByDistance.drl", input, "decision", response);
		return response.getCustomPrice();
	}

	private String module(long weight, long size, String country, String province) {
		ShippingInputParameters input = new ShippingInputParameters();
		input.setWeight(weight);
		input.setSize(size);
		input.setCountry(country);
		input.setProvince(province);
		DecisionResponse response = new DecisionResponse();
		fire("ShippingDecision.drl", input, "decision", response);
		return response.getModuleName();
	}

	private void fire(String rules, Object input, String global, Object response) {
		KieSession session = droolsBeanFactory.getKieSession(ResourceFactory.newClassPathResource(RULES + rules));
		session.insert(input);
		session.setGlobal(global, response);
		session.fireAllRules();
		session.dispose();
	}

}
