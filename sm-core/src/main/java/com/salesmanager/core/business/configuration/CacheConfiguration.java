package com.salesmanager.core.business.configuration;

import java.io.IOException;
import java.net.URISyntaxException;

import javax.cache.CacheManager;
import javax.cache.Caching;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.Cache;
import org.springframework.cache.jcache.JCacheCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

/**
 * Application cache (reference data, modules ...) backed by Ehcache 3 through JCache (JSR-107).
 */
@Configuration
public class CacheConfiguration {

	private static final String EHCACHE_PROVIDER = "org.ehcache.jsr107.EhcacheCachingProvider";
	private static final String OBJECT_CACHE = "com.shopizer.OBJECT_CACHE";

	@Bean(destroyMethod = "close")
	public CacheManager springCacheManager(@Value("classpath:/spring/ehcache.xml") Resource configuration)
			throws IOException, URISyntaxException {
		return Caching.getCachingProvider(EHCACHE_PROVIDER)
				.getCacheManager(configuration.getURL().toURI(), getClass().getClassLoader());
	}

	@Bean
	public JCacheCacheManager serviceCacheManager(CacheManager springCacheManager) {
		return new JCacheCacheManager(springCacheManager);
	}

	@Bean
	public Cache serviceCache(JCacheCacheManager serviceCacheManager) {
		return serviceCacheManager.getCache(OBJECT_CACHE);
	}

}
