package my.pi.cloud.unit.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import my.pi.cloud.auth.dto.SignUpDto;

class SignUpDtoTests {

  private static final String VALID_EMAIL = "alice@example.com";
  private static final String VALID_PASSWORD = "correct horse battery";

  private static ValidatorFactory validatorFactory;
  private static Validator validator;

  @BeforeAll
  static void createValidator() {
    validatorFactory = Validation.buildDefaultValidatorFactory();
    validator = validatorFactory.getValidator();
  }

  @AfterAll
  static void closeValidator() {
    validatorFactory.close();
  }

  @Test
  void normalizesEmail() {
    assertThat(new SignUpDto("  Alice@Example.COM ", VALID_PASSWORD).email()).isEqualTo(VALID_EMAIL);
  }

  @Test
  void reportsMissingFieldsAsViolations() {
    assertThat(invalidFields(new SignUpDto(null, null))).containsExactlyInAnyOrder("email", "password");
  }

  @Test
  void rejectsMalformedEmail() {
    assertThat(invalidFields(new SignUpDto("alice", VALID_PASSWORD))).containsExactly("email");
  }

  @ParameterizedTest
  @ValueSource(ints = { 12, 100 })
  void acceptsPasswordAtLengthLimits(int length) {
    assertThat(invalidFields(new SignUpDto(VALID_EMAIL, "a".repeat(length)))).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(ints = { 11, 101 })
  void rejectsPasswordOutsideLengthLimits(int length) {
    assertThat(invalidFields(new SignUpDto(VALID_EMAIL, "a".repeat(length)))).containsExactly("password");
  }

  @Test
  void hidesPasswordFromToString() {
    assertThat(new SignUpDto(VALID_EMAIL, VALID_PASSWORD).toString()).doesNotContain(VALID_PASSWORD);
  }

  private static Set<String> invalidFields(SignUpDto dto) {
    return validator.validate(dto).stream()
        .map(violation -> violation.getPropertyPath().toString())
        .collect(Collectors.toSet());
  }
}
