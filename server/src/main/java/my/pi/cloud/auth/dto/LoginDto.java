package my.pi.cloud.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import my.pi.cloud.common.user.EmailNormalizer;

public record LoginDto(
    @NotBlank @Email String email,
    @NotBlank @Size(max = 100) String password) {

  public LoginDto {
    email = EmailNormalizer.normalize(email);
  }

  @Override
  public final String toString() {
      return "LoginDto{ email: " + email + "}";
  }
}
