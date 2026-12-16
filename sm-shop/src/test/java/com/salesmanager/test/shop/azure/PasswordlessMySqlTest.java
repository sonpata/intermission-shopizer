package com.salesmanager.test.shop.azure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.ResourcePropertySource;

import com.azure.core.credential.AccessToken;
import com.azure.core.credential.TokenCredential;
import com.azure.identity.extensions.implementation.credential.TokenCredentialProviderOptions;
import com.azure.identity.extensions.implementation.credential.provider.TokenCredentialProvider;

import reactor.core.publisher.Mono;

/**
 * The database settings of the profile azure sign in with a Microsoft Entra token, and only send it to a server with a
 * trusted certificate. Runs against a local server that implements the login of the MySQL protocol and then rejects
 * the connection.
 */
public class PasswordlessMySqlTest {

	private static final String TOKEN = "entra-token";
	private static final String USER = "id-shopizer-app";
	private static final String STORE_PASSWORD = "changeit";
	private static final int ACCESS_DENIED = 1045;

	@TempDir
	static Path directory;
	private static Path keyStore;

	private static volatile String requestedScope;

	/** Takes the place of the managed identity */
	public static class TestCredentialProvider implements TokenCredentialProvider {

		public TestCredentialProvider(TokenCredentialProviderOptions options) {
		}

		@Override
		public TokenCredential get() {
			return get(null);
		}

		@Override
		public TokenCredential get(TokenCredentialProviderOptions options) {
			return request -> {
				requestedScope = request.getScopes().get(0);
				return Mono.just(new AccessToken(TOKEN, OffsetDateTime.now().plusHours(1)));
			};
		}
	}

	private record Login(String user, String password) {
	}

	@BeforeAll
	public static void createCertificate() throws Exception {
		keyStore = directory.resolve("server.p12");
		Process keytool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
				"-genkeypair", "-alias", "mysql", "-keyalg", "RSA", "-dname", "CN=localhost", "-ext",
				"san=dns:localhost", "-storetype", "PKCS12", "-keystore", keyStore.toString(), "-storepass",
				STORE_PASSWORD).redirectErrorStream(true).start();
		String output = new String(keytool.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertEquals(0, keytool.waitFor(), output);
		assertTrue(Files.exists(keyStore));
	}

	@BeforeEach
	public void reset() {
		requestedScope = null;
	}

	@Test
	public void signsInWithAToken() throws Exception {
		Login login = connect("&trustCertificateKeyStoreType=PKCS12&trustCertificateKeyStoreUrl=" + keyStore.toUri()
				+ "&trustCertificateKeyStorePassword=" + STORE_PASSWORD, ACCESS_DENIED);

		assertEquals(new Login(USER, TOKEN), login);
		assertEquals("https://ossrdbms-aad.database.windows.net/.default", requestedScope);
	}

	@Test
	public void doesNotSendTheTokenToAnUntrustedServer() throws Exception {
		assertNull(connect("", 0));
	}

	/**
	 * @return what the server received, null if the client gave up before the login
	 */
	private Login connect(String urlOptions, int expectedError) throws Exception {
		try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("localhost"))) {
			CompletableFuture<Login> login = CompletableFuture.supplyAsync(() -> {
				try (Socket socket = server.accept()) {
					return serve(socket);
				} catch (Exception e) {
					return null;
				}
			});

			StandardEnvironment settings = new StandardEnvironment();
			settings.getPropertySources().addFirst(new ResourcePropertySource("classpath:profiles/azure/database.properties"));
			settings.getPropertySources().addFirst(new MapPropertySource("environment variables",
					Map.of("MYSQL_HOST", "localhost", "MYSQL_DATABASE", "salesmanager", "MYSQL_USER", USER)));
			String url = settings.getRequiredProperty("db.jdbcUrl");
			assertFalse(url.contains("${"), url);
			url = url.replace(":3306/", ":" + server.getLocalPort() + "/") + urlOptions
					+ "&connectTimeout=10000&socketTimeout=10000&azure.tokenCredentialProviderClassName="
					+ TestCredentialProvider.class.getName();

			String jdbcUrl = url;
			SQLException error = assertThrows(SQLException.class, () -> DriverManager.getConnection(jdbcUrl,
					settings.getRequiredProperty("db.user"), settings.getRequiredProperty("db.password")).close());
			assertEquals(expectedError, error.getErrorCode(), error.toString());
			return login.get(20, TimeUnit.SECONDS);
		}
	}

	private static Login serve(Socket plain) throws Exception {
		plain.setSoTimeout(10000);
		// PROTOCOL_41, CONNECT_WITH_DB, SSL, TRANSACTIONS, SECURE_CONNECTION, PLUGIN_AUTH, LONG_PASSWORD
		int capabilities = 0x00080000 | 0x8000 | 0x2000 | 0x0800 | 0x0200 | 0x0008 | 0x0001;
		ByteArrayOutputStream greeting = new ByteArrayOutputStream();
		greeting.write(10);
		greeting.write("8.4.0\0".getBytes(StandardCharsets.US_ASCII));
		greeting.write(new byte[] {1, 0, 0, 0});
		greeting.write("12345678\0".getBytes(StandardCharsets.US_ASCII));
		greeting.write(new byte[] {(byte) capabilities, (byte) (capabilities >> 8), (byte) 255, 2, 0,
				(byte) (capabilities >> 16), (byte) (capabilities >> 24), 21});
		greeting.write(new byte[10]);
		greeting.write("123456789012\0caching_sha2_password\0".getBytes(StandardCharsets.US_ASCII));
		write(plain.getOutputStream(), 0, greeting.toByteArray());

		// the client asks for TLS before it sends the user name
		assertEquals(32, read(plain.getInputStream()).length);

		KeyStore keys = KeyStore.getInstance("PKCS12");
		try (InputStream in = Files.newInputStream(keyStore)) {
			keys.load(in, STORE_PASSWORD.toCharArray());
		}
		KeyManagerFactory keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
		keyManagers.init(keys, STORE_PASSWORD.toCharArray());
		SSLContext tls = SSLContext.getInstance("TLS");
		tls.init(keyManagers.getKeyManagers(), null, null);
		try (SSLSocket socket = (SSLSocket) tls.getSocketFactory().createSocket(plain, null, plain.getPort(), true)) {
			socket.setUseClientMode(false);

			// 32 bytes of flags, then the user name
			String response = new String(read(socket.getInputStream()), StandardCharsets.ISO_8859_1);
			String user = response.substring(32, response.indexOf('\0', 32));

			// as Azure does for Entra users: ask for the token
			write(socket.getOutputStream(), 3, "þmysql_clear_password\0".getBytes(StandardCharsets.ISO_8859_1));
			String password = new String(read(socket.getInputStream()), StandardCharsets.UTF_8);

			ByteArrayOutputStream denied = new ByteArrayOutputStream();
			denied.write(new byte[] {(byte) 0xff, (byte) ACCESS_DENIED, (byte) (ACCESS_DENIED >> 8)});
			denied.write("#28000End of test".getBytes(StandardCharsets.US_ASCII));
			write(socket.getOutputStream(), 5, denied.toByteArray());
			return new Login(user, password.substring(0, password.indexOf('\0')));
		}
	}

	private static byte[] read(InputStream in) throws IOException {
		DataInputStream data = new DataInputStream(in);
		int length = data.readUnsignedByte() | data.readUnsignedByte() << 8 | data.readUnsignedByte() << 16;
		data.readUnsignedByte();
		return data.readNBytes(length);
	}

	private static void write(OutputStream out, int sequence, byte[] payload) throws IOException {
		ByteArrayOutputStream packet = new ByteArrayOutputStream();
		packet.write(new byte[] {(byte) payload.length, (byte) (payload.length >> 8), 0, (byte) sequence});
		packet.write(payload);
		out.write(packet.toByteArray());
		out.flush();
	}

}
