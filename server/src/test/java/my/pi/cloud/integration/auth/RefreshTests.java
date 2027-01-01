package my.pi.cloud.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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

class RefreshTests extends IntegrationTest {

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
    assertThat(post("/signup", credentials()).getStatus()).isEqualTo(HttpStatus.CREATED);
  }

  @Test
  void keepsTheSameChainAcrossRefreshes() {
    String first = logIn();
    String second = refresh(first);
    String third = refresh(second);

    assertThat(List.of(first, second, third)).doesNotHaveDuplicates();
    assertThat(chainOf(second)).isEqualTo(chainOf(first));
    assertThat(chainOf(third)).isEqualTo(chainOf(first));
  }

  @Test
  void returnsAccessTokenAcceptedOnProtectedRoutes() {
    var response = post("/refresh", Map.of("refreshToken", logIn()));

    // The route does not exist: 404 means the request went through the security filters.
    HttpStatusCode status = client.get().uri("/protected-route")
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + response.getResponseBody().get("accessToken"))
        .exchange()
        .returnResult()
        .getStatus();
    assertThat(status).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void revokesTheChainWhenUsedTokenComesBack() {
    String stolen = logIn();
    String active = refresh(stolen);
    update(stolen, "used_at = now() - interval '1 minute'");

    assertThat(refreshStatus(stolen)).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(refreshStatus(active)).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void leavesOtherDevicesLoggedInWhenChainIsRevoked() {
    String desktop = logIn();
    String phone = logIn();
    refresh(phone);
    update(phone, "used_at = now() - interval '1 minute'");

    assertThat(refreshStatus(phone)).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(refreshStatus(desktop)).isEqualTo(HttpStatus.OK);
  }

  @Test
  void keepsTheChainWhenTokenIsSentAgainWithinTheGracePeriod() {
    String used = logIn();
    String active = refresh(used);

    // Just used, whatever the speed of the machine running the test.
    update(used, "used_at = now()");

    assertThat(refreshStatus(used)).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(refreshStatus(active)).isEqualTo(HttpStatus.OK);
  }

  @Test
  void rejectsUnknownToken() {
    assertThat(refreshStatus(UUID.randomUUID().toString())).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void rejectsExpiredToken() {
    String token = logIn();
    update(token, "expires_at = now() - interval '1 second'");

    assertThat(refreshStatus(token)).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void rejectsRevokedToken() {
    String token = logIn();
    update(token, "revoked_at = now()");

    assertThat(refreshStatus(token)).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void acceptsOnlyOneOfSimultaneousRefreshes() throws Exception {
    String token = logIn();
    int requests = 8;
    CountDownLatch start = new CountDownLatch(1);
    Callable<HttpStatusCode> refresh = () -> {
      start.await();
      return refreshStatus(token);
    };

    List<HttpStatusCode> statuses = new ArrayList<>();
    try (var executor = Executors.newFixedThreadPool(requests)) {
      List<Future<HttpStatusCode>> responses = new ArrayList<>();
      for (int i = 0; i < requests; i++) {
        responses.add(executor.submit(refresh));
      }
      start.countDown();
      for (Future<HttpStatusCode> response : responses) {
        statuses.add(response.get());
      }
    }

    assertThat(statuses).containsOnly(HttpStatus.OK, HttpStatus.UNAUTHORIZED);
    assertThat(statuses).containsOnlyOnce(HttpStatus.OK);
  }

  private String logIn() {
    return refreshTokenOf(post("/login", credentials()));
  }

  private String refresh(String token) {
    return refreshTokenOf(post("/refresh", Map.of("refreshToken", token)));
  }

  private HttpStatusCode refreshStatus(String token) {
    return post("/refresh", Map.of("refreshToken", token)).getStatus();
  }

  private static String refreshTokenOf(EntityExchangeResult<Map<String, Object>> response) {
    assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
    return (String) response.getResponseBody().get("refreshToken");
  }

  private UUID chainOf(String token) {
    return jdbcTemplate.queryForObject(
        "SELECT chain_id FROM refresh_tokens WHERE token_hash = encode(sha256(convert_to(?, 'UTF8')), 'hex')",
        UUID.class, token);
  }

  private void update(String token, String assignment) {
    int rows = jdbcTemplate.update(
        "UPDATE refresh_tokens SET " + assignment
            + " WHERE token_hash = encode(sha256(convert_to(?, 'UTF8')), 'hex')",
        token);
    assertThat(rows).isEqualTo(1);
  }

  private Map<String, Object> credentials() {
    return Map.of("email", email, "password", PASSWORD);
  }

  private EntityExchangeResult<Map<String, Object>> post(String path, Map<String, Object> body) {
    return client.post().uri(path)
        .contentType(MediaType.APPLICATION_JSON)
        .body(body)
        .exchange()
        .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
        .returnResult();
  }
}
