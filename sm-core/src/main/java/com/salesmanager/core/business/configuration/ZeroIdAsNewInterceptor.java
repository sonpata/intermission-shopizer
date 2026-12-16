package com.salesmanager.core.business.configuration;

import org.hibernate.Interceptor;

import com.salesmanager.core.model.generic.SalesManagerEntity;

/**
 * Treats an entity carrying the id 0 as new.
 * <p>
 * API models default their id to 0 and that value is copied to the entities. Up to
 * Hibernate 5 merging such an entity inserted it; since Hibernate 6.6 it is taken for
 * a deleted row and fails with a StaleObjectStateException. Generated ids start at 1.
 */
public class ZeroIdAsNewInterceptor implements Interceptor {

	@Override
	public Boolean isTransient(Object entity) {
		if (entity instanceof SalesManagerEntity<?, ?> managed
				&& managed.getId() instanceof Number id && id.longValue() == 0) {
			return Boolean.TRUE;
		}
		// let Hibernate decide
		return null;
	}
}
