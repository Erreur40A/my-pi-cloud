package my.pi.cloud.auth;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import my.pi.cloud.auth.dto.SignUpDto;
import my.pi.cloud.common.user.UserRepository;
import my.pi.cloud.common.user.entity.User;

@Service
public class UserService {
  
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private static final Logger logger = LoggerFactory.getLogger(UserService.class);

  public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder){
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
  }

  @Transactional
  public void signup(SignUpDto signUpDto){
    String hash = passwordEncoder.encode(signUpDto.password());

    User user = new User(signUpDto.email(), hash);
    try {
      userRepository.create(user);
    } catch (DataIntegrityViolationException e) {
      if(isEmailUniqueViolation(e)) {
        logger.warn("Email already in use");
        throw new ResponseStatusException(HttpStatus.CONFLICT);
      } 
      throw e;
    }
  }

  private boolean isEmailUniqueViolation(DataIntegrityViolationException e) {
    if(e.getCause() instanceof ConstraintViolationException cve)
      return "users_email_unique".equals(cve.getConstraintName());
    return false;
  }
}
