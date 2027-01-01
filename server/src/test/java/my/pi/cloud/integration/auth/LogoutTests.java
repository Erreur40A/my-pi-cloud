package my.pi.cloud.integration.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

// No request carries an access token: a user idle for a while must still be able to log out.
class LogoutTests extends AuthIntegrationTest {

  @Test
  void rejectsRefreshTokenAfterLogout() {
    String token = logIn();

    assertThat(logOut(token)).isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(refreshStatus(token)).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void leavesOtherDevicesLoggedIn() {
    String desktop = logIn();

    logOut(logIn());

    assertThat(refreshStatus(desktop)).isEqualTo(HttpStatus.OK);
  }

  @Test
  void acceptsUnknownToken() {
    assertThat(logOut(UUID.randomUUID().toString())).isEqualTo(HttpStatus.NO_CONTENT);
  }

  @Test
  void logsOutEveryDevice() {
    String desktop = logIn();
    String phone = logIn();

    assertThat(logOutEverywhere(phone)).isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(refreshStatus(phone)).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(refreshStatus(desktop)).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  @Test
  void leavesOtherUsersLoggedIn() {
    String bob = logIn(signUp("bob"));

    logOutEverywhere(logIn());

    assertThat(refreshStatus(bob)).isEqualTo(HttpStatus.OK);
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "used_at = now()",
      "revoked_at = now()",
      "expires_at = now() - interval '1 second'"
  })
  void refusesToLogOutEveryDeviceWithDeadToken(String assignment) {
    String desktop = logIn();
    String dead = logIn();
    updateToken(dead, assignment);

    assertThat(logOutEverywhere(dead)).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(refreshStatus(desktop)).isEqualTo(HttpStatus.OK);
  }

  @Test
  void refusesToLogOutEveryDeviceWithUnknownToken() {
    assertThat(logOutEverywhere(UUID.randomUUID().toString())).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  private HttpStatusCode logOut(String token) {
    return postToken("/logout", token).getStatus();
  }

  private HttpStatusCode logOutEverywhere(String token) {
    return postToken("/logout/all", token).getStatus();
  }
}
