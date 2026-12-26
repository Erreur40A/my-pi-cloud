package my.pi.cloud.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import my.pi.cloud.auth.dto.SignUpDto;


@RestController 
public class UserController {

  private final UserService userService;

  public UserController(UserService userService){
    this.userService = userService;
  }

  @PostMapping("/signup")
  @ResponseStatus(HttpStatus.CREATED)
  public void signup(@RequestBody @Valid SignUpDto signUpDto) {
    userService.signup(signUpDto);
  }
    
}
