package my.pi.cloud.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import my.pi.cloud.integration.IntegrationTest;

// Signs up one user per test and gives access to its refresh tokens.
abstract class AuthIntegrationTest extends IntegrationTest {

  private static final String PASSWORD = "correct horse battery";

  @LocalServerPort
  private int port;

  @Autowired
  protected JdbcTemplate jdbcTemplate;

  protected RestTestClient client;

  private String email;

  @BeforeEach
  void signUpUser() {
    client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    email = signUp("alice");
  }

  protected String signUp(String name) {
    String address = name + "-" + UUID.randomUUID() + "@example.com";
    assertThat(post("/signup", credentials(address)).getStatus()).isEqualTo(HttpStatus.CREATED);
    return address;
  }

  protected String logIn() {
    return logIn(email);
  }

  protected String logIn(String address) {
    return refreshTokenOf(post("/login", credentials(address)));
  }

  protected String refresh(String token) {
    return refreshTokenOf(postToken("/refresh", token));
  }

  protected HttpStatusCode refreshStatus(String token) {
    return postToken("/refresh", token).getStatus();
  }

  protected EntityExchangeResult<Map<String, Object>> postToken(String path, String token) {
    return post(path, Map.of("refreshToken", token));
  }

  protected void updateToken(String token, String assignment) {
    int rows = jdbcTemplate.update(
        "UPDATE refresh_tokens SET " + assignment
            + " WHERE token_hash = encode(sha256(convert_to(?, 'UTF8')), 'hex')",
        token);
    assertThat(rows).isEqualTo(1);
  }

  private static String refreshTokenOf(EntityExchangeResult<Map<String, Object>> response) {
    assertThat(response.getStatus()).isEqualTo(HttpStatus.OK);
    return (String) response.getResponseBody().get("refreshToken");
  }

  private static Map<String, Object> credentials(String address) {
    return Map.of("email", address, "password", PASSWORD);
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
