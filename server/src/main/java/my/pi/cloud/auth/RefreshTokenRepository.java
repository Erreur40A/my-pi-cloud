package my.pi.cloud.auth;

import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import my.pi.cloud.auth.entity.RefreshToken;

@Repository
public class RefreshTokenRepository {

  @PersistenceContext
  private EntityManager entityManager;

  public void create(RefreshToken refreshToken){
    entityManager.persist(refreshToken);
  }
}
