package my.pi.cloud.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import my.pi.cloud.auth.dto.LoginDto;
import my.pi.cloud.auth.dto.LoginResponseDto;
import my.pi.cloud.auth.dto.RefreshTokenDto;
import my.pi.cloud.auth.dto.SignUpDto;
import my.pi.cloud.auth.entity.RefreshToken;
import my.pi.cloud.common.user.UserRepository;
import my.pi.cloud.common.user.entity.User;

@Service
public class AuthService {
  
  private final String dummyPwdHash;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final TransactionTemplate transactionTemplate;
  private final TokenService tokenService;
  private final RefreshTokenRepository refreshTokenRepository;
  private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

  public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TransactionTemplate transactionTemplate, TokenService tokenService, RefreshTokenRepository refreshTokenRepository){
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.transactionTemplate = transactionTemplate;
    this.tokenService = tokenService;
    this.refreshTokenRepository = refreshTokenRepository;

    this.dummyPwdHash = this.passwordEncoder.encode(UUID.randomUUID().toString());
  }

  public void signup(SignUpDto signUpDto){
    String hash = passwordEncoder.encode(signUpDto.password());

    User user = new User(signUpDto.email(), hash);

    try {
      transactionTemplate.executeWithoutResult(status -> {
        userRepository.create(user);
      });
    } catch (DataIntegrityViolationException e) {
      if(isEmailUniqueViolation(e)) {
        logger.warn("Signup : Email already in use");
        throw new ResponseStatusException(HttpStatus.CONFLICT);
      } 
      throw e;
    }
  }

  public LoginResponseDto login(LoginDto loginDto){
    Optional<User> user = userRepository.findByEmail(loginDto.email());

    if(user.isEmpty()){
      // same response time as a wrong password, so timing does not reveal which emails exist
      passwordEncoder.matches(loginDto.password(), dummyPwdHash);

      logger.warn("Login : unknown email");
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }

    if(!passwordEncoder.matches(loginDto.password(), user.get().getPasswordHash())){
      logger.warn("Login : bad password for user {}", user.get().getId());
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }

    String accessToken = tokenService.createAccessToken(user.get().getId());
    UUID refreshTokenValue = tokenService.createRefreshToken();
    String hashRefreshToken = tokenService.hashRefreshToken(refreshTokenValue);
   
    RefreshToken refreshToken = new RefreshToken(
      user.get().getId(),
      UUID.randomUUID(), 
      hashRefreshToken,
      Instant.now().plus(Duration.ofDays(30))
    );

    transactionTemplate.executeWithoutResult(status -> {
      refreshTokenRepository.create(refreshToken);
    });

    return new LoginResponseDto(accessToken, refreshTokenValue.toString());
  }

  public LoginResponseDto refresh(RefreshTokenDto refreshTokenDto){
    String oldRefreshTokenHash = tokenService.hashRefreshToken(refreshTokenDto.refreshToken());
    
    Optional<LoginResponseDto> loginResponseDto = transactionTemplate.execute(status -> {
      int numberOfRowsUpdated = refreshTokenRepository.markAsUsed(oldRefreshTokenHash);
      Optional<RefreshToken> oldRefreshToken = refreshTokenRepository.findRefreshTokenHash(oldRefreshTokenHash);

      if(oldRefreshToken.isEmpty()) return Optional.empty();
   
      if(oldRefreshToken.get().getUsedAt() != null){
        long diff = Duration.between(oldRefreshToken.get().getUsedAt(), Instant.now()).toSeconds();

        if(numberOfRowsUpdated == 0 && diff >= 3 && oldRefreshToken.get().getRevokedAt() == null){
          logger.warn("Refresh : token reuse detected for user {}, chain revoked", oldRefreshToken.get().getUserId());
          refreshTokenRepository.revokeChain(oldRefreshToken.get());
          return Optional.empty();
        }
      }

      if(numberOfRowsUpdated == 0) return Optional.empty();

      String accessToken = tokenService.createAccessToken(oldRefreshToken.get().getUserId());
      UUID refreshToken = tokenService.createRefreshToken();

      RefreshToken newRefreshToken = new RefreshToken(
        oldRefreshToken.get().getUserId(), 
        oldRefreshToken.get().getChainId(),
        tokenService.hashRefreshToken(refreshToken),
        Instant.now().plus(Duration.ofDays(30))
      );

      refreshTokenRepository.create(newRefreshToken);

      return Optional.ofNullable(new LoginResponseDto(accessToken, refreshToken.toString()));
    });

    if(loginResponseDto.isEmpty()){
      logger.warn("Refresh : refresh refused");
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }

    return loginResponseDto.get();
  }

  public void logout(RefreshTokenDto refreshTokenDto){
    String refreshTokenHash = tokenService.hashRefreshToken(refreshTokenDto.refreshToken());
    Optional<RefreshToken> refreshToken = refreshTokenRepository.findRefreshTokenHash(refreshTokenHash);

    if(refreshToken.isEmpty()) return;
    
    transactionTemplate.executeWithoutResult(status -> {
      refreshTokenRepository.revokeChain(refreshToken.get());
    });
  }

  public void logoutAll(RefreshTokenDto refreshTokenDto){
    String refreshTokenHash = tokenService.hashRefreshToken(refreshTokenDto.refreshToken());
    Optional<RefreshToken> refreshToken = refreshTokenRepository.findRefreshTokenHash(refreshTokenHash);

    if(refreshToken.isEmpty() || !refreshToken.get().isActive()){
      logger.warn("LogoutAll : invalid token");
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
    
    transactionTemplate.executeWithoutResult(status -> {
      refreshTokenRepository.revokeAllToken(refreshToken.get());
    });
  }

  private boolean isEmailUniqueViolation(DataIntegrityViolationException e) {
    if(e.getCause() instanceof ConstraintViolationException cve)
      return "users_email_unique".equals(cve.getConstraintName());
    return false;
  }

}
