package com.salesmanager.core.business.modules.cms.content.azure;

import java.net.URLConnection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.content.ContentAssetsManager;
import com.salesmanager.core.business.modules.cms.impl.AzureBlobCacheManagerImpl;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.content.OutputContentFile;

/**
 * Static content management with Azure Blob Storage. As with the other cloud
 * implementations, folders are not supported and folder paths are ignored.
 */
public class AzureStaticContentAssetsManagerImpl implements ContentAssetsManager {

	private static final long serialVersionUID = 1L;

	private static final Logger LOGGER = LoggerFactory.getLogger(AzureStaticContentAssetsManagerImpl.class);

	private transient AzureBlobCacheManagerImpl cmsManager;

	@Override
	public OutputContentFile getFile(String merchantStoreCode, Optional<String> folderPath, FileContentType fileContentType, String contentName)
			throws ServiceException {
		try {
			return cmsManager.download(nodePath(merchantStoreCode, fileContentType) + contentName);
		} catch (final Exception e) {
			LOGGER.error("Error while getting file", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public List<String> getFileNames(String merchantStoreCode, Optional<String> folderPath, FileContentType fileContentType)
			throws ServiceException {
		try {
			return listFiles(merchantStoreCode, fileContentType).stream().map(this::getName).collect(Collectors.toList());
		} catch (final Exception e) {
			LOGGER.error("Error while getting file names", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public List<OutputContentFile> getFiles(String merchantStoreCode, Optional<String> folderPath, FileContentType fileContentType)
			throws ServiceException {
		try {
			List<OutputContentFile> files = new ArrayList<>();
			for (String blobName : listFiles(merchantStoreCode, fileContentType)) {
				files.add(cmsManager.download(blobName));
			}
			return files;
		} catch (final Exception e) {
			LOGGER.error("Error while getting files", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public void addFile(String merchantStoreCode, Optional<String> folderPath, InputContentFile inputStaticContentData) throws ServiceException {
		try {
			String nodePath = nodePath(merchantStoreCode, inputStaticContentData.getFileContentType());
			cmsManager.upload(nodePath + inputStaticContentData.getFileName(), inputStaticContentData.getFile(),
					inputStaticContentData.getMimeType());
		} catch (final Exception e) {
			LOGGER.error("Error while adding file", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public void addFiles(String merchantStoreCode, Optional<String> folderPath, List<InputContentFile> inputStaticContentDataList)
			throws ServiceException {
		if (CollectionUtils.isNotEmpty(inputStaticContentDataList)) {
			for (InputContentFile inputFile : inputStaticContentDataList) {
				this.addFile(merchantStoreCode, folderPath, inputFile);
			}
		}
	}

	@Override
	public void removeFile(String merchantStoreCode, FileContentType staticContentType, String fileName, Optional<String> folderPath)
			throws ServiceException {
		try {
			cmsManager.delete(nodePath(merchantStoreCode, staticContentType) + fileName);
		} catch (final Exception e) {
			LOGGER.error("Error while removing file", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public void removeFiles(String merchantStoreCode, Optional<String> folderPath) throws ServiceException {
		try {
			cmsManager.deleteAll(nodePath(merchantStoreCode));
		} catch (final Exception e) {
			LOGGER.error("Error while removing folder", e);
			throw new ServiceException(e);
		}
	}

	@Override
	public void addFolder(String merchantStoreCode, String folderName, Optional<String> folderPath) throws ServiceException {
		// folders are not supported
	}

	@Override
	public void removeFolder(String merchantStoreCode, String folderName, Optional<String> folderPath) throws ServiceException {
		// folders are not supported
	}

	@Override
	public List<String> listFolders(String merchantStoreCode, Optional<String> path) throws ServiceException {
		// folders are not supported
		return Collections.emptyList();
	}

	private List<String> listFiles(String merchantStoreCode, FileContentType fileContentType) {
		return cmsManager.listFolder(nodePath(merchantStoreCode, fileContentType)).stream()
				.filter(name -> !StringUtils.isBlank(URLConnection.guessContentTypeFromName(name)))
				.collect(Collectors.toList());
	}

	@Override
	public AzureBlobCacheManagerImpl getCmsManager() {
		return cmsManager;
	}

	public void setCmsManager(AzureBlobCacheManagerImpl cmsManager) {
		this.cmsManager = cmsManager;
	}

}
