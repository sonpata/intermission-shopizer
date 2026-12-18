package com.salesmanager.core.business.configuration;

import org.hibernate.Interceptor;

import com.salesmanager.core.model.common.description.Description;
import com.salesmanager.core.model.generic.SalesManagerEntity;

/**
 * Treats entities with id 0 as new.
 * 
 * Api models default their id to 0, so "create" requests reach the repositories with id 0 instead of
 * null and are merged. Up to Hibernate 6.5 a merge inserted a row when the id did not exist; since 6.6 it
 * fails with an optimistic locking error unless the entity is known to be transient. Generated ids start
 * at 1, 0 is never a persistent id.
 */
public class UnsavedEntityInterceptor implements Interceptor {

	@Override
	public Boolean isTransient(Object entity) {
		Object id = null;
		if (entity instanceof SalesManagerEntity) {
			id = ((SalesManagerEntity<?, ?>) entity).getId();
		} else if (entity instanceof Description) {
			id = ((Description) entity).getId();
		}
		if (id instanceof Number && ((Number) id).longValue() == 0) {
			return Boolean.TRUE;
		}
		return null; // let Hibernate decide
	}

}
