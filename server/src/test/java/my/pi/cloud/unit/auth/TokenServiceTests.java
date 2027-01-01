package my.pi.cloud.unit.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import my.pi.cloud.auth.TokenService;

class TokenServiceTests {

  private static final SecretKey KEY = new SecretKeySpec(
      "test-secret-of-exactly-32-bytes!".getBytes(StandardCharsets.UTF_8), "HmacSHA256");

  private final TokenService tokenService =
      new TokenService(NimbusJwtEncoder.withSecretKey(KEY).build());

  @Test
  void createsAccessTokenOfTheUserValidFor15Minutes() {
    UUID userId = UUID.randomUUID();

    Jwt jwt = NimbusJwtDecoder.withSecretKey(KEY).build().decode(tokenService.createAccessToken(userId));

    assertThat(jwt.getClaims()).containsOnlyKeys("sub", "iat", "exp");
    assertThat(jwt.getSubject()).isEqualTo(userId.toString());
    assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
  }

  @Test
  void hashesRefreshTokenWithSha256InHexadecimal() {
    UUID token = UUID.fromString("0b9c5f2e-7d41-4c8a-9e36-1f2a3b4c5d6e");

    // printf %s 0b9c5f2e-7d41-4c8a-9e36-1f2a3b4c5d6e | sha256sum
    assertThat(tokenService.hashRefreshToken(token))
        .isEqualTo("18683a724e5f006ab0c4d9d2e3bbb1ae80802263bccc56d1615e37172b647269");
  }
}
