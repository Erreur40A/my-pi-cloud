package my.pi.cloud.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import jakarta.servlet.DispatcherType;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http
      .csrf(csrf -> csrf.disable())
      .formLogin(formLogin -> formLogin.disable())
      .httpBasic(httpBasic -> httpBasic.disable())
      .logout(logout -> logout.disable())
      .authorizeHttpRequests(authorize -> authorize
          .requestMatchers("/actuator/health").permitAll()
          .requestMatchers(HttpMethod.POST, "/signup").permitAll()
          .requestMatchers(HttpMethod.POST, "/login").permitAll()
          .requestMatchers(HttpMethod.POST, "/refresh").permitAll()
          .requestMatchers(HttpMethod.POST, "/logout").permitAll()
          .requestMatchers(HttpMethod.POST, "/logout/all").permitAll()
          .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
          .anyRequest().authenticated()
      )
      .oauth2ResourceServer(configure -> configure.jwt(Customizer.withDefaults()));

    return http.build();
  }

  @Bean
  public PasswordEncoder passwordEncoder(){
    return new Argon2PasswordEncoder(16, 32, 1, 19456, 2);
  }
}
