package my.pi.cloud.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import my.pi.cloud.auth.dto.SignUpDto;
import my.pi.cloud.common.user.UserRepository;
import my.pi.cloud.common.user.entity.User;

@Service
public class UserService {
  
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;

  public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder){
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
  }

  @Transactional
  public void signup(SignUpDto signUpDto){
    String hash = passwordEncoder.encode(signUpDto.password());

    User user = new User(signUpDto.email(), hash);
    userRepository.create(user);
  }
}
