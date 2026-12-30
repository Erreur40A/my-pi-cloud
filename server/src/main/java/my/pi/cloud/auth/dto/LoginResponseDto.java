package my.pi.cloud.auth.dto;

public record LoginResponseDto (String accessToken){ 

  @Override
  public final String toString(){
    return "LoginResponseDto{ accessToken : *** }";
  }
}
