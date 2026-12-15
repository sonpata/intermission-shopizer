package com.salesmanager.core.business.configuration;

import org.hibernate.Interceptor;

import com.salesmanager.core.model.common.description.Description;
import com.salesmanager.core.model.generic.SalesManagerEntity;

/**
 * Treats entities with id 0 as new. The API models use 0 as default id and the mappers copy it to the entities.
 * Hibernate 5 inserted such entities on merge, Hibernate 6.6 takes them for deleted rows and throws a
 * StaleObjectStateException.
 */
public class ZeroIdInterceptor implements Interceptor {

	@Override
	public Boolean isTransient(Object entity) {
		Object id = null;
		if (entity instanceof SalesManagerEntity) {
			id = ((SalesManagerEntity<?, ?>) entity).getId();
		} else if (entity instanceof Description) {
			id = ((Description) entity).getId();
		}
		// null: let Hibernate decide
		return id instanceof Number && ((Number) id).longValue() == 0 ? Boolean.TRUE : null;
	}
}
