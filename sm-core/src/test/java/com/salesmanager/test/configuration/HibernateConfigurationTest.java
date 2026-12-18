package com.salesmanager.test.configuration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.salesmanager.core.model.reference.country.Country;
import com.salesmanager.core.model.reference.language.Language;
import com.salesmanager.core.model.system.SystemNotification;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;

/**
 * Covers the Hibernate 6 settings existing databases and api clients depend on
 */
@RunWith(SpringRunner.class)
@SpringBootTest(classes = ConfigurationTest.class)
public class HibernateConfigurationTest {

	@PersistenceContext
	private EntityManager em;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@Autowired
	private CacheManager cacheManager;

	private TransactionTemplate tx;

	@Before
	public void setUp() {
		tx = new TransactionTemplate(transactionManager);
	}

	/**
	 * With a stored value of 7 the former generator had used ids up to 349
	 */
	@Test
	public void idsContinueAfterThoseOfTheFormerGenerator() {
		int updated = tx.execute(status -> em.createNativeQuery(
				"update SALESMANAGER.SM_SEQUENCER set SEQ_COUNT = 7 where SEQ_NAME = 'SYST_NOTIF_SEQ_NEXT_VAL'")
				.executeUpdate());
		assertEquals(1, updated);
		Long id = tx.execute(status -> {
			SystemNotification notification = new SystemNotification();
			notification.setKey("test");
			em.persist(notification);
			return notification.getId();
		});
		assertTrue("id " + id + " may already be in use", id >= 350);
	}

	/**
	 * Api models use 0 for "no id yet"
	 */
	@Test
	public void mergingAnEntityWithIdZeroInsertsIt() {
		Language saved = tx.execute(status -> {
			Language language = new Language("zz");
			language.setId(0);
			return em.merge(language);
		});
		assertTrue(saved.getId() > 0);
		tx.executeWithoutResult(status -> em.remove(em.find(Language.class, saved.getId())));
	}

	@Test
	public void countriesAreReadFromTheSecondLevelCache() {
		Integer id = tx.execute(status -> {
			Country country = new Country("QQ");
			em.persist(country);
			return country.getId();
		});
		tx.executeWithoutResult(status -> em.find(Country.class, id));

		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		boolean enabled = statistics.isStatisticsEnabled();
		statistics.setStatisticsEnabled(true);
		try {
			long hits = statistics.getSecondLevelCacheHitCount();
			long statements = statistics.getPrepareStatementCount();
			assertNotNull(tx.execute(status -> em.find(Country.class, id)));
			assertEquals(hits + 1, statistics.getSecondLevelCacheHitCount());
			assertEquals(statements, statistics.getPrepareStatementCount());
		} finally {
			statistics.setStatisticsEnabled(enabled);
			tx.executeWithoutResult(status -> em.remove(em.find(Country.class, id)));
		}
	}

	@Test
	public void cachesUsedByTheServicesExist() {
		for (String name : new String[] { "zoneByCode", "languageByCode", "countrByCode", "countriesMap" }) {
			assertNotNull(name, cacheManager.getCache(name));
		}
	}

}
