package com.salesmanager.core.business.modules.cms.impl;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import com.azure.core.util.Context;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.models.BlobItem;
import com.azure.storage.blob.models.ListBlobsOptions;
import com.azure.storage.blob.options.BlobParallelUploadOptions;
import com.salesmanager.core.model.content.OutputContentFile;

/**
 * Interaction with Azure Blob Storage
 * https://learn.microsoft.com/azure/storage/blobs/storage-quickstart-blobs-java
 *
 * Authenticates with the connection string when there is one, otherwise with
 * DefaultAzureCredential (managed identity, environment variables, Azure CLI...)
 * against the configured endpoint.
 *
 * The container has to exist. Blobs have no ACL of their own in Azure: to serve
 * files directly from the storage account the container needs the public access
 * level "blob".
 */
public class AzureBlobCacheManagerImpl implements CMSManager {

  private static final String DEFAULT_CONTAINER_NAME = "shopizer";

  private final String containerName;
  private final String endpoint;
  private final String connectionString;

  private BlobContainerClient containerClient;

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

  /** Creates or overwrites a blob. */
  public void upload(String blobName, InputStream data, String contentType) {
    // the content type drives how browsers handle files served from the container
    String type = StringUtils.defaultIfBlank(contentType, URLConnection.guessContentTypeFromName(blobName));
    BlobParallelUploadOptions options = new BlobParallelUploadOptions(data)
        .setHeaders(new BlobHttpHeaders().setContentType(type));
    container().getBlobClient(blobName).uploadWithResponse(options, null, Context.NONE);
  }

  public OutputContentFile download(String blobName) {
    ByteArrayOutputStream content = new ByteArrayOutputStream();
    container().getBlobClient(blobName).downloadStream(content);
    OutputContentFile file = new OutputContentFile();
    file.setFile(content);
    return file;
  }

  /** Names of all blobs starting with the prefix, whatever their depth. */
  public List<String> list(String prefix) {
    List<String> names = new ArrayList<>();
    for (BlobItem item : container().listBlobs(new ListBlobsOptions().setPrefix(prefix), null)) {
      names.add(item.getName());
    }
    return names;
  }

  /** Names of the blobs directly under the folder, sub folders are left out. */
  public List<String> listFolder(String folder) {
    List<String> names = new ArrayList<>();
    for (BlobItem item : container().listBlobsByHierarchy(folder)) {
      if (!Boolean.TRUE.equals(item.isPrefix())) {
        names.add(item.getName());
      }
    }
    return names;
  }

  /** Deletes a blob, a missing blob is not an error. */
  public void delete(String blobName) {
    container().getBlobClient(blobName).deleteIfExists();
  }

  /** Deletes all blobs starting with the prefix. */
  public void deleteAll(String prefix) {
    list(prefix).forEach(this::delete);
  }

  /**
   * Built on first use since this bean exists whatever the CMS method is. The
   * client is thread safe and holds the connection pool, so it is shared.
   */
  private synchronized BlobContainerClient container() {
    if (containerClient == null) {
      BlobServiceClientBuilder builder = new BlobServiceClientBuilder();
      if (StringUtils.isNotBlank(connectionString)) {
        builder.connectionString(connectionString);
      } else if (StringUtils.isNotBlank(endpoint)) {
        builder.endpoint(endpoint).credential(new DefaultAzureCredentialBuilder().build());
      } else {
        throw new IllegalStateException(
            "Azure Blob Storage requires AZURE_STORAGE_CONNECTION_STRING or config.cms.azure.endpoint");
      }
      containerClient = builder.buildClient().getBlobContainerClient(containerName);
    }
    return containerClient;
  }

}
