package com.salesmanager.test.azure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericXmlApplicationContext;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.MapPropertySource;

import com.salesmanager.core.business.modules.cms.content.StaticContentFileManagerImpl;
import com.salesmanager.core.business.modules.cms.content.azure.AzureStaticContentAssetsManagerImpl;
import com.salesmanager.core.business.modules.cms.product.ProductFileManagerImpl;
import com.salesmanager.core.business.modules.cms.product.azure.AzureProductContentFileManager;
import com.salesmanager.core.business.utils.CoreConfiguration;

/**
 * config.cms.method=azure selects the Azure file managers
 */
public class AzureCmsConfigurationTest {

	@Test
	public void azureIsUsedForAllFiles() {
		try (GenericXmlApplicationContext context = new GenericXmlApplicationContext()) {
			context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of(
					"config.cms.method", "azure",
					"config.cms.azure.container", "my-container",
					"config.cms.store.location", "unused",
					"config.cms.files.location", "unused",
					"config.cms.http.path.location", "unused")));
			context.registerBean(PropertySourcesPlaceholderConfigurer.class);
			context.registerBean("coreConfiguration", CoreConfiguration.class);
			context.load("classpath:/spring/shopizer-core-cms.xml");
			// Infinispan is shared by all tests of this jvm and must not be started with the settings above
			context.addBeanFactoryPostProcessor(beans -> {
				for (String name : beans.getBeanDefinitionNames()) {
					beans.getBeanDefinition(name).setLazyInit(true);
				}
			});
			context.refresh();

			ProductFileManagerImpl products = context.getBean("productFileManager", ProductFileManagerImpl.class);
			StaticContentFileManagerImpl content = context.getBean("contentFileManager", StaticContentFileManagerImpl.class);
			StaticContentFileManagerImpl downloads = context.getBean("productDownloadsFileManager",
					StaticContentFileManagerImpl.class);

			AzureProductContentFileManager azureProducts = assertInstanceOf(AzureProductContentFileManager.class,
					products.getUploadImage());
			AzureStaticContentAssetsManagerImpl azureContent = assertInstanceOf(AzureStaticContentAssetsManagerImpl.class,
					content.getUploadFile());
			assertInstanceOf(AzureStaticContentAssetsManagerImpl.class, downloads.getUploadFile());
			assertEquals("my-container", azureContent.getCmsManager().getRootName());
			assertSame(azureContent.getCmsManager(), azureProducts.getCmsManager());
		}
	}

}
