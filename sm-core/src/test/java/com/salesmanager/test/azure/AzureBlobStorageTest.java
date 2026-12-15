package com.salesmanager.test.azure;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.util.HtmlUtils;

import com.salesmanager.core.business.exception.ServiceException;
import com.salesmanager.core.business.modules.cms.content.azure.AzureStaticContentAssetsManagerImpl;
import com.salesmanager.core.business.modules.cms.impl.AzureCacheManagerImpl;
import com.salesmanager.core.business.modules.cms.product.azure.AzureProductContentFileManager;
import com.salesmanager.core.model.catalog.product.Product;
import com.salesmanager.core.model.catalog.product.image.ProductImage;
import com.salesmanager.core.model.content.FileContentType;
import com.salesmanager.core.model.content.ImageContentFile;
import com.salesmanager.core.model.content.InputContentFile;
import com.salesmanager.core.model.merchant.MerchantStore;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Runs against a local http server which implements the few operations of Azure Blob Storage that are used. It keeps
 * the files in memory and lists them in pages of two.
 */
public class AzureBlobStorageTest {

	private static final String STORE = "DEFAULT";
	private static final Optional<String> NO_PATH = Optional.empty();
	private static final String CONTAINER_PATH = "/account/container";
	private static final int PAGE_SIZE = 2;

	private record Stored(byte[] content, String contentType) {
	}

	private final ConcurrentSkipListMap<String, Stored> blobs = new ConcurrentSkipListMap<>();
	private HttpServer server;
	private AzureStaticContentAssetsManagerImpl content;
	private AzureProductContentFileManager products;

	@BeforeEach
	public void setUp() throws Exception {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext(CONTAINER_PATH, this::handle);
		server.start();

		AzureCacheManagerImpl storage = new AzureCacheManagerImpl("container", "",
				"DefaultEndpointsProtocol=http;AccountName=account;AccountKey=c2VjcmV0;BlobEndpoint=http://localhost:"
						+ server.getAddress().getPort() + "/account;");
		content = new AzureStaticContentAssetsManagerImpl();
		content.setCmsManager(storage);
		products = new AzureProductContentFileManager();
		products.setCmsManager(storage);
	}

	@AfterEach
	public void tearDown() {
		server.stop(0);
	}

	@Test
	public void contentFiles() throws Exception {
		add("logo.png", FileContentType.LOGO, "logo", "image/png");
		add("a.jpg", FileContentType.IMAGE, "old", "image/jpeg");
		add("a.jpg", FileContentType.IMAGE, "new", null);

		assertEquals(Set.of("files/DEFAULT/LOGO/logo.png", "files/DEFAULT/a.jpg"), blobs.keySet());
		assertEquals("image/jpeg", blobs.get("files/DEFAULT/a.jpg").contentType());
		assertEquals("new", read("a.jpg", FileContentType.IMAGE));
		// without the files in sub folders
		assertEquals(List.of("a.jpg"), content.getFileNames(STORE, NO_PATH, FileContentType.IMAGE));
		assertEquals(1, content.getFiles(STORE, NO_PATH, FileContentType.LOGO).size());

		content.removeFile(STORE, FileContentType.IMAGE, "a.jpg", NO_PATH);
		content.removeFile(STORE, FileContentType.IMAGE, "a.jpg", NO_PATH);
		assertEquals(Set.of("files/DEFAULT/LOGO/logo.png"), blobs.keySet());
		assertThrows(ServiceException.class, () -> read("a.jpg", FileContentType.IMAGE));
	}

	@Test
	public void fileNamesAreKept() throws Exception {
		for (String name : List.of("with space.png", "50%.png", "a%20b.png", "a+b.png", "größe.png", "a#b?.png")) {
			add(name, FileContentType.IMAGE, name, "image/png");
			assertEquals(Set.of("files/DEFAULT/" + name), blobs.keySet());
			assertEquals(name, read(name, FileContentType.IMAGE));
			assertEquals(List.of(name), content.getFileNames(STORE, NO_PATH, FileContentType.IMAGE));
			content.removeFiles(STORE, NO_PATH);
			assertTrue(blobs.isEmpty(), name);
		}
	}

	@Test
	public void removeFilesKeepsOtherStores() throws Exception {
		for (int i = 0; i < 5; i++) {
			add(i + ".jpg", FileContentType.IMAGE, "a", "image/jpeg");
		}
		add("logo.png", FileContentType.LOGO, "logo", "image/png");
		content.addFile("DEFAULT2", NO_PATH, file("b.jpg", FileContentType.IMAGE, "b", "image/jpeg"));

		content.removeFiles(STORE, NO_PATH);

		assertEquals(Set.of("files/DEFAULT2/b.jpg"), blobs.keySet());
	}

	@Test
	public void productImages() throws Exception {
		ProductImage first = image("sku", "1.png");
		ProductImage second = image("sku", "2.png");
		ProductImage other = image("sku2", "1.png");
		for (ProductImage image : List.of(first, second, other)) {
			for (FileContentType size : List.of(FileContentType.PRODUCT, FileContentType.PRODUCTLG)) {
				ImageContentFile file = new ImageContentFile();
				file.setFileContentType(size);
				file.setFile(new ByteArrayInputStream(new byte[] { 1, 2 }));
				products.addProductImage(image, file);
			}
		}
		assertEquals(Set.of("products/DEFAULT/sku/SMALL/1.png", "products/DEFAULT/sku/LARGE/1.png",
				"products/DEFAULT/sku/SMALL/2.png", "products/DEFAULT/sku/LARGE/2.png",
				"products/DEFAULT/sku2/SMALL/1.png", "products/DEFAULT/sku2/LARGE/1.png"), blobs.keySet());
		assertEquals("image/png", blobs.get("products/DEFAULT/sku/SMALL/1.png").contentType());
		assertEquals(6, products.getImages(STORE, FileContentType.PRODUCT).size());
		assertArrayEquals(new byte[] { 1, 2 },
				products.getImages(STORE, FileContentType.PRODUCT).get(0).getFile().toByteArray());

		products.removeProductImage(first);
		assertEquals(4, blobs.size());
		products.removeProductImages(second.getProduct());
		assertEquals(Set.of("products/DEFAULT/sku2/SMALL/1.png", "products/DEFAULT/sku2/LARGE/1.png"), blobs.keySet());
		products.removeImages(STORE);
		assertTrue(blobs.isEmpty());
	}

	@Test
	public void missingConfigurationIsAnError() {
		content.setCmsManager(new AzureCacheManagerImpl("", "", ""));

		assertThrows(ServiceException.class, () -> add("a.jpg", FileContentType.IMAGE, "a", null));
	}

	private void add(String name, FileContentType type, String text, String mimeType) throws ServiceException {
		content.addFile(STORE, NO_PATH, file(name, type, text, mimeType));
	}

	private String read(String name, FileContentType type) throws ServiceException {
		return content.getFile(STORE, NO_PATH, type, name).getFile().toString(StandardCharsets.UTF_8);
	}

	private static InputContentFile file(String name, FileContentType type, String text, String mimeType) {
		InputContentFile file = new InputContentFile();
		file.setFileName(name);
		file.setFileContentType(type);
		file.setMimeType(mimeType);
		file.setFile(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
		return file;
	}

	private static ProductImage image(String sku, String name) {
		MerchantStore store = new MerchantStore();
		store.setCode(STORE);
		Product product = new Product();
		product.setSku(sku);
		product.setMerchantStore(store);
		ProductImage image = new ProductImage();
		image.setProduct(product);
		image.setProductImage(name);
		return image;
	}

	// ---- Blob Storage

	private void handle(HttpExchange exchange) throws IOException {
		byte[] body = exchange.getRequestBody().readAllBytes();
		String query = exchange.getRequestURI().getRawQuery();
		// getPath decodes the percent encoding only, a plus sign stays
		String name = exchange.getRequestURI().getPath().substring(CONTAINER_PATH.length());
		name = name.startsWith("/") ? name.substring(1) : name;
		exchange.getResponseHeaders().add("Last-Modified", "Tue, 15 Dec 2026 12:00:00 GMT");
		exchange.getResponseHeaders().add("ETag", "\"1\"");

		if (query != null && query.contains("comp=list")) {
			exchange.getResponseHeaders().add("Content-Type", "application/xml");
			respond(exchange, 200, list(query).getBytes(StandardCharsets.UTF_8));
		} else if ("PUT".equals(exchange.getRequestMethod()) && query == null) {
			blobs.put(name, new Stored(body, exchange.getRequestHeaders().getFirst("x-ms-blob-content-type")));
			respond(exchange, 201, new byte[0]);
		} else if ("GET".equals(exchange.getRequestMethod()) && blobs.containsKey(name)) {
			byte[] stored = blobs.get(name).content();
			exchange.getResponseHeaders().add("Content-Range",
					"bytes 0-" + (stored.length - 1) + "/" + stored.length);
			respond(exchange, 200, stored);
		} else if ("DELETE".equals(exchange.getRequestMethod()) && blobs.remove(name) != null) {
			respond(exchange, 202, new byte[0]);
		} else {
			exchange.getResponseHeaders().add("x-ms-error-code", "BlobNotFound");
			respond(exchange, 404, new byte[0]);
		}
	}

	private String list(String query) {
		Map<String, String> parameters = new ConcurrentSkipListMap<>();
		for (String parameter : query.split("&")) {
			String[] parts = parameter.split("=", 2);
			parameters.put(parts[0], URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
		}
		String prefix = parameters.getOrDefault("prefix", "");
		List<String> names = blobs.tailMap(parameters.getOrDefault("marker", "")).keySet().stream()
				.filter(name -> name.startsWith(prefix)).limit(PAGE_SIZE + 1L).toList();

		StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?><EnumerationResults><Blobs>");
		names.stream().limit(PAGE_SIZE).forEach(name -> xml.append("<Blob><Name>")
				.append(HtmlUtils.htmlEscape(name, "UTF-8")).append("</Name><Properties/></Blob>"));
		xml.append("</Blobs><NextMarker>");
		if (names.size() > PAGE_SIZE) {
			xml.append(HtmlUtils.htmlEscape(names.get(PAGE_SIZE), "UTF-8"));
		}
		return xml.append("</NextMarker></EnumerationResults>").toString();
	}

	private static void respond(HttpExchange exchange, int status, byte[] body) throws IOException {
		exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
		if (body.length > 0) {
			exchange.getResponseBody().write(body);
		}
		exchange.close();
	}

}
