package my.pi.cloud.common.user;

import java.util.Optional;

import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import my.pi.cloud.common.user.entity.User;

@Repository
public class UserRepository {

  @PersistenceContext
  private EntityManager entityManager;

  public void create(User user) {
    this.entityManager.persist(user);
  }

  public Optional<User> findByEmail(String email){
    TypedQuery<User> query = entityManager.createQuery("SELECT u FROM User u WHERE u.email = :email", User.class);

    return Optional.ofNullable(query.setParameter("email", email).getSingleResultOrNull());
  } 
}
