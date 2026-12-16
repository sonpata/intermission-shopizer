package com.salesmanager.core.business.modules.cms.impl;

import org.apache.commons.lang3.StringUtils;

import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobContainerClientBuilder;

/**
 * Connection to the Azure Blob Storage container holding CMS files.
 * <p>
 * Authenticates with a storage connection string when one is configured, otherwise with the
 * storage account endpoint and {@code DefaultAzureCredential} (managed identity, environment
 * variables, Azure CLI login).
 * <p>
 * The container is not created by the application. Files are served to browsers directly from the
 * container, so it has to allow anonymous read access to blobs.
 */
public class AzureBlobCacheManagerImpl implements CMSManager {

  private static final String DEFAULT_CONTAINER_NAME = "shopizer";

  private final String containerName;
  private final String endpoint;
  private final String connectionString;

  private volatile BlobContainerClient containerClient;

  public AzureBlobCacheManagerImpl(String containerName, String endpoint, String connectionString) {
    this.containerName = StringUtils.defaultIfBlank(containerName, DEFAULT_CONTAINER_NAME);
    this.endpoint = endpoint;
    this.connectionString = connectionString;
  }

  @Override
  public String getRootName() {
    return containerName;
  }

  @Override
  public String getLocation() {
    return endpoint;
  }

  /** Built on first use so that an unconfigured Azure does not affect other CMS methods. */
  public BlobContainerClient getContainerClient() {
    BlobContainerClient client = containerClient;
    if (client == null) {
      synchronized (this) {
        client = containerClient;
        if (client == null) {
          client = buildContainerClient();
          containerClient = client;
        }
      }
    }
    return client;
  }

  private BlobContainerClient buildContainerClient() {
    BlobContainerClientBuilder builder = new BlobContainerClientBuilder();
    if (StringUtils.isNotBlank(connectionString)) {
      builder.connectionString(connectionString);
    } else if (StringUtils.isNotBlank(endpoint)) {
      builder.endpoint(endpoint).credential(new DefaultAzureCredentialBuilder().build());
    } else {
      throw new IllegalStateException(
          "Set config.cms.azure.connectionString or config.cms.azure.endpoint");
    }
    return builder.containerName(containerName).buildClient();
  }

}
