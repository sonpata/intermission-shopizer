package com.salesmanager.core.business.modules.cms.impl;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;

import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.models.BlobItem;
import com.azure.storage.blob.models.ListBlobsOptions;
import com.azure.storage.blob.options.BlobParallelUploadOptions;

/** Blob operations shared by the Azure CMS implementations. */
public final class AzureBlobUtils {

  private static final String DEFAULT_CONTENT_TYPE = "application/octet-stream";

  private AzureBlobUtils() {}

  /** Creates or overwrites a blob. */
  public static void upload(BlobContainerClient container, String blobName, InputStream content,
      String contentType) throws IOException {
    // Browsers render files straight from the container, so the content type has to be right
    String type = StringUtils.isNotBlank(contentType) ? contentType
        : StringUtils.defaultIfBlank(URLConnection.guessContentTypeFromName(blobName),
            DEFAULT_CONTENT_TYPE);
    BlobParallelUploadOptions options =
        new BlobParallelUploadOptions(BinaryData.fromBytes(IOUtils.toByteArray(content)))
            .setHeaders(new BlobHttpHeaders().setContentType(type));
    container.getBlobClient(blobName).uploadWithResponse(options, null, null);
  }

  public static byte[] download(BlobContainerClient container, String blobName) {
    return container.getBlobClient(blobName).downloadContent().toBytes();
  }

  /** Names of all blobs below the prefix, including those in sub folders. */
  public static List<String> list(BlobContainerClient container, String prefix) {
    List<String> names = new ArrayList<>();
    for (BlobItem item : container.listBlobs(new ListBlobsOptions().setPrefix(prefix), null)) {
      names.add(item.getName());
    }
    return names;
  }

  /** Names of the blobs directly inside the folder. */
  public static List<String> listFolder(BlobContainerClient container, String folder) {
    List<String> names = new ArrayList<>();
    for (BlobItem item : container.listBlobsByHierarchy(folder)) {
      if (!Boolean.TRUE.equals(item.isPrefix())) {
        names.add(item.getName());
      }
    }
    return names;
  }

  public static void delete(BlobContainerClient container, String blobName) {
    container.getBlobClient(blobName).deleteIfExists();
  }

  /** Blob storage has no folders to delete, so every blob below the prefix is removed. */
  public static void deleteFolder(BlobContainerClient container, String prefix) {
    list(container, prefix).forEach(name -> delete(container, name));
  }

}
