package my.pi.cloud.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignUpDto( @NotBlank @Email String email, 
                         @NotBlank @Size(min = 12, max = 100) String password) {
  
  public SignUpDto {
    if (email != null) {
      email = email.trim().toLowerCase();
    }
  }

  @Override
  public final String toString() {
      return "SignUpDto{ email: " + email + "}";
  }
}
