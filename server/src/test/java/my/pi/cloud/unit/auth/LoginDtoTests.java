package my.pi.cloud.unit.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import my.pi.cloud.auth.dto.LoginDto;

class LoginDtoTests {

  private static final String EMAIL = "alice@example.com";
  private static final String PASSWORD = "correct horse battery";

  @Test
  void normalizesEmail() {
    assertThat(new LoginDto("  Alice@Example.COM ", PASSWORD).email()).isEqualTo(EMAIL);
  }

  @Test
  void acceptsPasswordShorterThanSignUpMinimum() {
    try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
      assertThat(factory.getValidator().validate(new LoginDto(EMAIL, "short"))).isEmpty();
    }
  }

  @Test
  void hidesPasswordFromToString() {
    assertThat(new LoginDto(EMAIL, PASSWORD).toString()).doesNotContain(PASSWORD);
  }
}
