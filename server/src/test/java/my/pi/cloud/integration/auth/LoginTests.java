package my.pi.cloud.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;

import my.pi.cloud.integration.IntegrationTest;

class LoginTests extends IntegrationTest {

  private static final String PASSWORD = "correct horse battery";

  // JUnit creates one instance per test: every test gets a user of its own.
  private final String email = "alice-" + UUID.randomUUID() + "@example.com";

  @LocalServerPort
  private int port;

  @MockitoSpyBean
  private PasswordEncoder passwordEncoder;

  private RestTestClient client;

  @BeforeEach
  void signUpUser() {
    client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    assertThat(post("/signup", email, PASSWORD).getStatus()).isEqualTo(HttpStatus.CREATED);
  }

  @Test
  void acceptsRightPasswordWhateverTheEmailCase() {
    HttpStatusCode status = post("/login", " " + email.toUpperCase(Locale.ROOT) + " ", PASSWORD).getStatus();

    assertThat(status.is2xxSuccessful()).isTrue();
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

  @Test
  void answersPasswordShorterThanSignUpMinimumLikeWrongPassword() {
    assertThat(post("/login", email, "short").getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void hashesPasswordAtTheSameCostWhenEmailIsUnknown() {
    post("/login", "nobody@example.com", PASSWORD);

    ArgumentCaptor<String> dummyHash = ArgumentCaptor.forClass(String.class);
    verify(passwordEncoder).matches(eq(PASSWORD), dummyHash.capture());
    assertThat(argon2Parameters(dummyHash.getValue()))
        .isEqualTo(argon2Parameters(passwordEncoder.encode(PASSWORD)));
  }

  // $argon2id$v=19$m=…,t=…,p=…$<salt>$<hash> without the salt and the hash
  private static List<String> argon2Parameters(String encoded) {
    return List.of(encoded.split("\\$")).subList(1, 4);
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
