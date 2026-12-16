package com.salesmanager.core.business.modules.cms.impl;

import org.infinispan.manager.EmbeddedCacheManager;
import com.salesmanager.core.business.modules.cms.tree.TreeCache;

public interface CacheManager extends CMSManager {

  EmbeddedCacheManager getManager();

  TreeCache getTreeCache();

}
