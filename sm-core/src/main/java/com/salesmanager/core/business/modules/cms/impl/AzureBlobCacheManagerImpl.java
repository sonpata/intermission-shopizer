package com.salesmanager.core.business.modules.cms.impl;

import org.apache.commons.lang3.StringUtils;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.PublicAccessType;

/**
 * Holds the Azure Blob Storage container used by the CMS.
 *
 * The container is created on first use if it does not exist. It is created
 * with blob-level anonymous read access so that stored files are publicly
 * reachable by URL, which mirrors the public-read ACL used with S3.
 *
 * Authentication uses a storage account connection string
 * (config.cms.azure.connectionString).
 */
public class AzureBlobCacheManagerImpl implements CMSManager {

  private static final String DEFAULT_CONTAINER_NAME = "shopizer";

  private final String containerName;
  private final String connectionString;

  private volatile BlobContainerClient containerClient;

  public AzureBlobCacheManagerImpl(String containerName, String connectionString) {
    this.containerName =
        StringUtils.isBlank(containerName) ? DEFAULT_CONTAINER_NAME : containerName;
    this.connectionString = connectionString;
  }

  @Override
  public String getRootName() {
    return containerName;
  }

  /**
   * Azure Blob Storage is addressed by account, not by region, so there is no location to
   * report.
   */
  @Override
  public String getLocation() {
    return null;
  }

  /**
   * Returns the container client, creating the container when it is missing.
   */
  public BlobContainerClient getContainerClient() {
    BlobContainerClient client = containerClient;
    if (client == null) {
      synchronized (this) {
        client = containerClient;
        if (client == null) {
          client = new BlobServiceClientBuilder().connectionString(connectionString)
              .buildClient().getBlobContainerClient(containerName);
          if (client.createIfNotExists()) {
            client.setAccessPolicy(PublicAccessType.BLOB, null);
          }
          containerClient = client;
        }
      }
    }
    return client;
  }
}
