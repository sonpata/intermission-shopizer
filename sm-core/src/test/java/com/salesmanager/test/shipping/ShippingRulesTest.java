package com.salesmanager.test.shipping;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.kie.api.runtime.KieSession;
import org.kie.internal.io.ResourceFactory;

import com.salesmanager.core.business.configuration.DroolsBeanFactory;
import com.salesmanager.core.business.modules.integration.shipping.impl.DecisionResponse;
import com.salesmanager.core.business.modules.integration.shipping.impl.ShippingInputParameters;

/**
 * Runs the shipping rules without spring, guards the behaviour across drools versions
 */
public class ShippingRulesTest {

	private static final String RULES = "com/salesmanager/drools/rules/";

	private static DecisionResponse decide(String rules, ShippingInputParameters input) {
		KieSession session = new DroolsBeanFactory().getKieSession(ResourceFactory.newClassPathResource(RULES + rules));
		DecisionResponse response = new DecisionResponse();
		session.insert(input);
		session.setGlobal("decision", response);
		session.fireAllRules();
		session.dispose();
		return response;
	}

	private static String price(long distance) {
		ShippingInputParameters input = new ShippingInputParameters();
		input.setDistance(distance);
		return decide("PriceByDistance.drl", input).getCustomPrice();
	}

	private static String module(long weight, long size, String country, String province) {
		ShippingInputParameters input = new ShippingInputParameters();
		input.setWeight(weight);
		input.setSize(size);
		input.setCountry(country);
		input.setProvince(province);
		return decide("ShippingDecision.drl", input).getModuleName();
	}

	@Test
	public void priceByDistance() {
		// both rules match below 530 km, the last one wins
		assertEquals("140", price(100));
		assertEquals("140", price(1000));
		assertNull(price(4000));
	}

	@Test
	public void shippingDecision() {
		assertEquals("canadapost", module(10, 10, "CA", "QC"));
		assertEquals("priceByDistance", module(70, 10, "CA", "QC"));
		assertNull(module(70, 10, "CA", "ON"));
		assertNull(module(10, 10, "US", "NY"));
	}

}
