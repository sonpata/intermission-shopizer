package com.salesmanager.core.business.configuration;

import java.io.Serializable;

import org.hibernate.Interceptor;

import com.salesmanager.core.model.common.description.Description;
import com.salesmanager.core.model.generic.SalesManagerEntity;

/**
 * The API model ({@code com.salesmanager.shop.model.entity.Entity}) defaults
 * the id of new objects to {@code 0}, and mappers copy it to the JPA entities.
 * Such entities are therefore not "new" for Spring Data and are merged.
 *
 * <p>
 * Hibernate 5 inserted a merged entity when no row existed for its id. Since
 * Hibernate 6.6 this raises an optimistic locking failure ("Row was updated or
 * deleted by another transaction (or unsaved-value mapping was incorrect)").
 * This interceptor tells Hibernate that an entity whose generated id is
 * {@code 0} is transient, which restores the previous behaviour: the entity
 * (and cascaded children) are inserted with a newly generated id.
 * </p>
 */
public class ZeroIdTransientInterceptor implements Interceptor, Serializable {

	private static final long serialVersionUID = 1L;

	@Override
	public Boolean isTransient(Object entity) {
		Object id = null;
		if (entity instanceof SalesManagerEntity<?, ?> salesManagerEntity) {
			id = salesManagerEntity.getId();
		} else if (entity instanceof Description description) {
			id = description.getId();
		}
		if (id instanceof Number number && number.longValue() == 0L) {
			return Boolean.TRUE;
		}
		return null; // let Hibernate decide
	}

}
