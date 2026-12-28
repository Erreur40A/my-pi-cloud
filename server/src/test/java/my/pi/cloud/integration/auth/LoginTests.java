package my.pi.cloud.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import my.pi.cloud.integration.IntegrationTest;

class LoginTests extends IntegrationTest {

  private static final String PASSWORD = "correct horse battery";

  // JUnit creates one instance per test: every test gets a user of its own.
  private final String email = "alice-" + UUID.randomUUID() + "@example.com";

  @LocalServerPort
  private int port;

  private RestTestClient client;

  @BeforeEach
  void signUpUser() {
    client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    assertThat(post("/signup", email, PASSWORD).getStatus()).isEqualTo(HttpStatus.CREATED);
  }

  @Test
  void acceptsRightPassword() {
    assertThat(post("/login", email, PASSWORD).getStatus().is2xxSuccessful()).isTrue();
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
