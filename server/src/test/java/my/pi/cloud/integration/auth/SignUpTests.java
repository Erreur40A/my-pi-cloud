package my.pi.cloud.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.client.RestTestClient;

import my.pi.cloud.integration.IntegrationTest;

class SignUpTests extends IntegrationTest {

  private static final String PASSWORD = "correct horse battery";

  // JUnit creates one instance per test: every test gets an address of its own.
  private final String email = "alice-" + UUID.randomUUID() + "@example.com";

  @LocalServerPort
  private int port;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Autowired
  private PasswordEncoder passwordEncoder;

  private RestTestClient client;

  @BeforeEach
  void createClient() {
    client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
  }

  @Test
  void createsUserWithArgon2idHash() {
    assertThat(signUp(email, PASSWORD)).isEqualTo(HttpStatus.CREATED);

    assertThat(storedHashes()).singleElement().satisfies(hash -> {
      // The only place that pins the parameters of the spec: weakening them must be deliberate.
      assertThat(hash).startsWith("$argon2id$v=19$m=19456,t=2,p=1$");
      assertThat(passwordEncoder.matches(PASSWORD, hash)).isTrue();
    });
  }

  @Test
  void rejectsEmailAlreadyInUseWhateverItsCase() {
    signUp(email, PASSWORD);

    assertThat(signUp(" " + email.toUpperCase(Locale.ROOT) + " ", PASSWORD)).isEqualTo(HttpStatus.CONFLICT);
    assertThat(storedHashes()).hasSize(1);
  }

  @Test
  void rejectsInvalidBody() {
    assertThat(signUp(email, "too short")).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(storedHashes()).isEmpty();
  }

  @Test
  void refusesOtherRoutesWithoutAuthentication() {
    HttpStatusCode status = client.get().uri("/unknown").exchange()
        .returnResult(Void.class).getStatus();

    // 403 for now; the login will bring the entry point that answers 401.
    assertThat(status).isIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
  }

  private HttpStatusCode signUp(String email, String password) {
    return client.post().uri("/signup")
        .contentType(MediaType.APPLICATION_JSON)
        .body(Map.of("email", email, "password", password))
        .exchange()
        .returnResult(Void.class)
        .getStatus();
  }

  private List<String> storedHashes() {
    return jdbcTemplate.queryForList(
        "SELECT password_hash FROM users WHERE email = ?", String.class, email);
  }
}
