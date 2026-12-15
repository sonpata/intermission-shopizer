package com.salesmanager.core.business.configuration;

import java.io.Serializable;

import org.hibernate.id.IntegralDataTypeHolder;
import org.hibernate.id.enhanced.AccessCallback;
import org.hibernate.id.enhanced.LegacyHiLoAlgorithmOptimizer;

/**
 * Keeps the id allocation scheme used before Hibernate 6
 * (<code>hibernate.id.new_generator_mappings=false</code>, MultipleHiLoPerTableGenerator).
 * <p>
 * Existing databases hold the number of the next <i>block</i> of ids in SM_SEQUENCER.SEQ_COUNT, so ids are
 * <code>SEQ_COUNT * allocationSize + n</code>. The default optimizer of Hibernate 6 reads the same column as an
 * <i>id</i> and would hand out ids that are already in use.
 */
public class LegacyHiLoOptimizer extends LegacyHiLoAlgorithmOptimizer {

	public LegacyHiLoOptimizer(Class<?> returnClass, int incrementSize) {
		// the parent class uses blocks of incrementSize + 1
		super(returnClass, incrementSize - 1);
	}

	@Override
	public synchronized Serializable generate(AccessCallback callback) {
		return super.generate(new AccessCallback() {

			/** Hibernate 6 returns the stored value + 1, the old generator returned the stored value. */
			@Override
			public IntegralDataTypeHolder getNextValue() {
				return callback.getNextValue().decrement();
			}

			@Override
			public String getTenantIdentifier() {
				return callback.getTenantIdentifier();
			}
		});
	}

}
