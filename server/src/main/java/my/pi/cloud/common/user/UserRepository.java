package my.pi.cloud.common.user;

import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import my.pi.cloud.common.user.entity.User;

@Repository
public class UserRepository {

  @PersistenceContext
  private EntityManager entityManager;

  public void create(User user) {
    this.entityManager.persist(user);
  }
}
