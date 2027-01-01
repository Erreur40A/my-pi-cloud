package my.pi.cloud.unit.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import my.pi.cloud.auth.AuthService;
import my.pi.cloud.auth.RefreshTokenRepository;
import my.pi.cloud.auth.SecurityConfig;
import my.pi.cloud.auth.TokenService;
import my.pi.cloud.auth.dto.LoginDto;
import my.pi.cloud.common.user.UserRepository;

class AuthServiceTests {

  private static final String UNKNOWN_EMAIL = "nobody@example.com";
  private static final String PASSWORD = "correct horse battery";

  private final UserRepository userRepository = mock(UserRepository.class);
  private final PasswordEncoder passwordEncoder = spy(new SecurityConfig().passwordEncoder());
  private final AuthService authService =
      new AuthService(userRepository, passwordEncoder, new TransactionTemplate(),
          mock(TokenService.class), mock(RefreshTokenRepository.class));

  @Test
  void hashesPasswordAtTheSameCostWhenEmailIsUnknown() {
    when(userRepository.findByEmail(UNKNOWN_EMAIL)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> authService.login(new LoginDto(UNKNOWN_EMAIL, PASSWORD)))
        .isInstanceOf(ResponseStatusException.class);

    ArgumentCaptor<String> dummyHash = ArgumentCaptor.forClass(String.class);
    verify(passwordEncoder).matches(eq(PASSWORD), dummyHash.capture());
    assertThat(argon2Parameters(dummyHash.getValue()))
        .isEqualTo(argon2Parameters(passwordEncoder.encode(PASSWORD)));
  }

  // $argon2id$v=19$m=…,t=…,p=…$<salt>$<hash> without the salt and the hash
  private static List<String> argon2Parameters(String encoded) {
    return List.of(encoded.split("\\$")).subList(1, 4);
  }
}
