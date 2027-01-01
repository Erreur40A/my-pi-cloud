package my.pi.cloud.auth.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record RefreshTokenDto(@NotNull UUID refreshToken) {

  @Override 
  public final String toString(){
    return "RefreshTokenDto{ refreshToken : *** }";
  }
}
