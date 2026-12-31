package my.pi.cloud.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;


@Service
public class TokenService {
  
  private final JwtEncoder jwtEncoder;
  private static final Logger logger = LoggerFactory.getLogger(TokenService.class);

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

  public UUID createRefreshToken(){
    return UUID.randomUUID();
  }

  public String hashRefreshToken(UUID uuid){
    byte[] byteHash;

    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byteHash = digest.digest(uuid.toString().getBytes(StandardCharsets.UTF_8));

    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }

    return HexFormat.of().formatHex(byteHash);
  }
}
