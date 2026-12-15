package com.salesmanager.core.business.modules.cms.impl;

import java.io.InputStream;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.models.BlobItem;
import com.azure.storage.blob.models.ListBlobsOptions;
import com.azure.storage.blob.options.BlobParallelUploadOptions;

/**
 * Interaction with Azure Blob Storage
 * 
 * Signs in with the connection string if there is one, otherwise with DefaultAzureCredential (managed identity,
 * environment variables, Azure CLI ...) on the endpoint.
 * 
 * The container has to exist. Browsers load the files directly from it (config.cms.contentUrl), so it needs the
 * public access level "blob". Azure has no access level for single files.
 */
public class AzureCacheManagerImpl implements CMSManager {

  private static final String DEFAULT_CONTAINER_NAME = "shopizer";

  private final String containerName;
  private final String endpoint;
  private final String connectionString;

  private BlobContainerClient container;

  public AzureCacheManagerImpl(String containerName, String endpoint, String connectionString) {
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

  public byte[] download(String name) {
    return container().getBlobClient(name).downloadContent().toBytes();
  }

  /**
   * Creates or replaces a file. Without a mime type it is derived from the file name.
   */
  public void upload(String name, InputStream content, String mimeType) {
    String contentType = StringUtils.defaultIfBlank(mimeType, URLConnection.guessContentTypeFromName(name));
    container().getBlobClient(name).uploadWithResponse(
        new BlobParallelUploadOptions(content).setHeaders(new BlobHttpHeaders().setContentType(contentType)),
        null, null);
  }

  /**
   * Names of all files below a path
   */
  public List<String> list(String path) {
    List<String> names = new ArrayList<String>();
    for (BlobItem blob : container().listBlobs(new ListBlobsOptions().setPrefix(path), null)) {
      names.add(blob.getName());
    }
    return names;
  }

  /**
   * Deletes a file, a missing file is not an error
   */
  public void delete(String name) {
    container().getBlobClient(name).deleteIfExists();
  }

  /**
   * Deletes all files below a path
   */
  public void deleteAll(String path) {
    list(path).forEach(this::delete);
  }

  /**
   * Created on first use, this bean also exists when another cms method is configured
   */
  private synchronized BlobContainerClient container() {
    if (container == null) {
      BlobServiceClientBuilder builder = new BlobServiceClientBuilder();
      if (StringUtils.isNotBlank(connectionString)) {
        builder.connectionString(connectionString);
      } else if (StringUtils.isNotBlank(endpoint)) {
        builder.endpoint(endpoint).credential(new DefaultAzureCredentialBuilder().build());
      } else {
        throw new IllegalStateException("Azure Blob Storage is not configured, set AZURE_STORAGE_CONNECTION_STRING"
            + " or config.cms.azure.endpoint");
      }
      BlobServiceClient service = builder.buildClient();
      container = service.getBlobContainerClient(containerName);
    }
    return container;
  }

}
