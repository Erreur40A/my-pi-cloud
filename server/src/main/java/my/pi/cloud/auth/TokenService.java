package my.pi.cloud.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class TokenService {
  
  private final JwtEncoder jwtEncoder;

  public TokenService(JwtEncoder jwtEncoder){
    this.jwtEncoder = jwtEncoder;
  }

  public String createAccessToken(UUID userId){
    Instant now = Instant.now();
    Instant expiresAt = now.plus(Duration.ofMinutes(15));

    JwtClaimsSet claims = JwtClaimsSet.builder()
                                      .issuedAt(now)
                                      .expiresAt(expiresAt)
                                      .subject(userId.toString())
                                      .build();

    JwtEncoderParameters jwtEncoderParameters = JwtEncoderParameters
      .from(JwsHeader.with(MacAlgorithm.HS256).build(), claims);

    return jwtEncoder.encode(jwtEncoderParameters).getTokenValue();
  }
}
