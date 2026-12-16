package com.salesmanager.core.business.utils;

import java.util.ArrayList;
import java.util.List;

import jakarta.inject.Inject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.Cache;
import org.springframework.cache.Cache.ValueWrapper;
import org.springframework.stereotype.Component;

import com.salesmanager.core.model.merchant.MerchantStore;

@Component("cache")
public class CacheUtils {
	
	
    @Inject
    @Qualifier("serviceCache")
    private Cache cache;
	
	
	public final static String REFERENCE_CACHE = "REF";
	
	private static final Logger LOGGER = LoggerFactory.getLogger(CacheUtils.class);

	private final static String KEY_DELIMITER = "_";
	


	public void putInCache(Object object, String keyName) throws Exception {

		cache.put(keyName, object);
		
	}
	

	public Object getFromCache(String keyName) throws Exception {

		ValueWrapper vw = cache.get(keyName);
		if(vw!=null) {
			return vw.get();
		}
		
		return null;
		
	}
	
	public List<String> getCacheKeys(MerchantStore store) throws Exception {

		List<String> returnKeys = new ArrayList<String>();
		for (javax.cache.Cache.Entry<Object, Object> entry : nativeCache()) {
			Object key = entry.getKey();
			if (isStoreKey(key)) {
				String sKey = (String) key;
				returnKeys.add(sKey.substring(sKey.indexOf(KEY_DELIMITER) + 1));
			}
		}

		return returnKeys;
	}

	@SuppressWarnings("unchecked")
	private javax.cache.Cache<Object, Object> nativeCache() {
		return (javax.cache.Cache<Object, Object>) cache.getNativeCache();
	}

	/** a key should be <storeId>_<rest of the key> */
	private boolean isStoreKey(Object key) {
		if (!(key instanceof String)) {
			LOGGER.debug("key {} is not a String", key);
			return false;
		}
		String sKey = (String) key;
		return sKey.indexOf(KEY_DELIMITER) > 0 && Character.isDigit(sKey.charAt(0));
	}

	public void shutDownCache() throws Exception {
		
	}
	
	public void removeFromCache(String keyName) throws Exception {
		cache.evict(keyName);
	}
	
	public void removeAllFromCache(MerchantStore store) throws Exception {
		for (javax.cache.Cache.Entry<Object, Object> entry : nativeCache()) {
			if (isStoreKey(entry.getKey())) {
				cache.evict(entry.getKey());
			}
		}
	}

}
