package my.pi.cloud.integration;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

// A real HTTP server rather than MockMvc: MockMvc never performs the container's
// forward to /error, so it would miss a 400 or a 409 turned into a 403.
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public abstract class IntegrationTest {

  private static final String OWNER_PASSWORD = "test-owner-password";
  private static final String APP_PASSWORD = "test-app-password";
  private static final String JWT_SECRET =
      Base64.getEncoder().encodeToString("test-secret-of-exactly-32-bytes!".getBytes(StandardCharsets.UTF_8));

  // Started once and shared by every test class; Testcontainers removes it when the JVM exits.
  private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.6")
      .withCopyToContainer(Transferable.of(OWNER_PASSWORD), "/run/secrets/db_owner_password")
      .withCopyToContainer(Transferable.of(APP_PASSWORD), "/run/secrets/db_app_password")
      .withCopyFileToContainer(
          MountableFile.forHostPath("../postgres/init/create-roles.sh"),
          "/docker-entrypoint-initdb.d/create-roles.sh");

  static {
    POSTGRES.start();
  }

  @DynamicPropertySource
  static void databaseProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.password", () -> APP_PASSWORD);
    registry.add("spring.flyway.password", () -> OWNER_PASSWORD);
    registry.add("cloud.jwt.secret", () -> JWT_SECRET);
  }
}
