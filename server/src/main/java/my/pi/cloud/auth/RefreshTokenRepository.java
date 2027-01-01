package my.pi.cloud.auth;

import java.util.Optional;

import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import my.pi.cloud.auth.entity.RefreshToken;

@Repository
public class RefreshTokenRepository {

  @PersistenceContext
  private EntityManager entityManager;

  public void create(RefreshToken refreshToken){
    entityManager.persist(refreshToken);
  }

  public Optional<RefreshToken> findRefreshTokenHash(String refreshTokenHash){
    TypedQuery<RefreshToken> query = entityManager.createQuery("SELECT t FROM RefreshToken t WHERE t.tokenHash = :refreshTokenHash", RefreshToken.class);

    return Optional.ofNullable(query.setParameter("refreshTokenHash", refreshTokenHash).getSingleResultOrNull());
  }

  public int markAsUsed(String refreshTokenHash){
    String updateQuery = "UPDATE refresh_tokens SET used_at = now() WHERE token_hash = ? AND used_at IS NULL AND revoked_at IS NULL AND expires_at > now()";

    Query query = entityManager.createNativeQuery(updateQuery);
    query.setParameter(1, refreshTokenHash);

    int numberOfRowUpdated = query.executeUpdate();
  
    return numberOfRowUpdated;
  }

  public void revokeChain(RefreshToken refreshToken){
    String revokeQuery = "UPDATE refresh_tokens SET revoked_at = now() WHERE chain_id = ? AND revoked_at IS NULL";

    Query query = entityManager.createNativeQuery(revokeQuery);
    query.setParameter(1, refreshToken.getChainId());

    query.executeUpdate();
  }

  public void revokeAllToken(RefreshToken refreshToken){
    String revokeQuery = "UPDATE refresh_tokens SET revoked_at = now() WHERE user_id = ? AND revoked_at IS NULL AND expires_at > now()";

    Query query = entityManager.createNativeQuery(revokeQuery);
    query.setParameter(1, refreshToken.getUserId());

    query.executeUpdate();
  }
}
