package my.pi.cloud.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import my.pi.cloud.integration.IntegrationTest;

class LoginTests extends IntegrationTest {

  private static final String PASSWORD = "correct horse battery";

  // JUnit creates one instance per test: every test gets a user of its own.
  private final String email = "alice-" + UUID.randomUUID() + "@example.com";

  @LocalServerPort
  private int port;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  private RestTestClient client;

  @BeforeEach
  void signUpUser() {
    client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    assertThat(post("/signup", email, PASSWORD).getStatus()).isEqualTo(HttpStatus.CREATED);
  }

  @Test
  void returnsTokenAcceptedOnProtectedRoutes() {
    // The route does not exist: 404 means the request went through the security filters.
    assertThat(getProtectedRoute(logIn("accessToken"))).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void rejectsTokenForgedForAnotherUser() {
    String[] parts = logIn("accessToken").split("\\.");
    String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
    String forgedPayload = payload.replaceFirst("\"sub\":\"[^\"]+\"", "\"sub\":\"" + UUID.randomUUID() + "\"");
    assertThat(forgedPayload).isNotEqualTo(payload);

    String forgedToken = String.join(".",
        parts[0],
        Base64.getUrlEncoder().withoutPadding().encodeToString(forgedPayload.getBytes(StandardCharsets.UTF_8)),
        parts[2]);

    assertThat(getProtectedRoute(forgedToken)).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void storesHashOfReturnedRefreshTokenFor30Days() {
    Map<String, Object> stored = storedRefreshToken(logIn("refreshToken"));

    assertThat(stored.get("email")).isEqualTo(email);
    assertThat(((Timestamp) stored.get("expires_at")).toInstant())
        .isCloseTo(Instant.now().plus(Duration.ofDays(30)), within(1, ChronoUnit.MINUTES));
  }

  @Test
  void startsNewTokenChainAtEachLogin() {
    Object phoneChain = storedRefreshToken(logIn("refreshToken")).get("chain_id");
    Object desktopChain = storedRefreshToken(logIn("refreshToken")).get("chain_id");

    assertThat(phoneChain).isNotEqualTo(desktopChain);
  }

  @Test
  void rejectsWrongPassword() {
    assertThat(post("/login", email, "wrong horse battery").getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void answersUnknownEmailLikeWrongPassword() {
    var wrongPassword = post("/login", email, "wrong horse battery");
    var unknownEmail = post("/login", "nobody@example.com", PASSWORD);

    assertThat(unknownEmail.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(bodyWithoutTimestamp(unknownEmail)).isEqualTo(bodyWithoutTimestamp(wrongPassword));
  }

  private String logIn(String returnedToken) {
    var response = post("/login", email, PASSWORD);
    assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
    assertThat(response.getResponseBody()).containsKey(returnedToken);
    return (String) response.getResponseBody().get(returnedToken);
  }

  private Map<String, Object> storedRefreshToken(String token) {
    List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
        SELECT u.email::text AS email, t.chain_id, t.expires_at
        FROM refresh_tokens t JOIN users u ON u.id = t.user_id
        WHERE t.token_hash = encode(sha256(convert_to(?, 'UTF8')), 'hex')
        """, token);
    assertThat(rows).hasSize(1);
    return rows.getFirst();
  }

  private HttpStatusCode getProtectedRoute(String token) {
    return client.get().uri("/protected-route")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
        .exchange()
        .returnResult()
        .getStatus();
  }

  private EntityExchangeResult<Map<String, Object>> post(String path, String email, String password) {
    return client.post().uri(path)
        .contentType(MediaType.APPLICATION_JSON)
        .body(Map.of("email", email, "password", password))
        .exchange()
        .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
        .returnResult();
  }

  private static Map<String, Object> bodyWithoutTimestamp(EntityExchangeResult<Map<String, Object>> result) {
    Map<String, Object> body = result.getResponseBody();
    assertThat(body).isNotNull().containsKey("timestamp");
    body.remove("timestamp");
    return body;
  }
}
