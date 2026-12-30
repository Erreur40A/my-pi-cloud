package my.pi.cloud.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import my.pi.cloud.common.user.EmailNormalizer;

public record SignUpDto( @NotBlank @Email String email, 
                         @NotBlank @Size(min = 12, max = 100) String password) {
  
  public SignUpDto {
    email = EmailNormalizer.normalize(email);
  }

  @Override
  public final String toString() {
      return "SignUpDto{ email: " + email + "}";
  }
}
