package my.pi.cloud.auth.dto;

public record LoginResponseDto (String accessToken, String refreshToken){ 

  @Override
  public final String toString(){
    return "LoginResponseDto{ accessToken : ***, refreshToken : *** }";
  }
}
