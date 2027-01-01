package my.pi.cloud.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import my.pi.cloud.auth.dto.LoginDto;
import my.pi.cloud.auth.dto.SignUpDto;
import my.pi.cloud.auth.dto.LoginResponseDto;
import my.pi.cloud.auth.dto.RefreshTokenDto;

@RestController 
public class AuthController {

  private final AuthService authService;

  public AuthController(AuthService authService){
    this.authService = authService;
  }

  @PostMapping("/signup")
  @ResponseStatus(HttpStatus.CREATED)
  public void signup(@RequestBody @Valid SignUpDto signUpDto) {
    authService.signup(signUpDto);
  }
    
  @PostMapping("/login")
  public LoginResponseDto login(@RequestBody @Valid LoginDto loginDto) {
    return authService.login(loginDto);
  }
    
  @PostMapping("/refresh")
  public LoginResponseDto refresh(@RequestBody @Valid RefreshTokenDto refreshTokenDto) {
    return authService.refresh(refreshTokenDto);
  }
}
