package my.pi.cloud.common.user.entity; 

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity 
@Table(name = "users", schema = "cloud")
public class User {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private UUID id;

  @Column(nullable = false, columnDefinition = "email")
  private String email;

  @Column(nullable = false, updatable = false)
  @Generated(event = EventType.INSERT)
  private Instant createdAt; 
  
  @Column(nullable = false)
  @Generated(event = { EventType.INSERT, EventType.UPDATE })
  private Instant updatedAt; 

  @Column(nullable = false)
  private String passwordHash;


  protected User() {}

  public User(String email, String passwordHash) {
    this.email = email;
    this.passwordHash = passwordHash;
  }

  public UUID getId() {
    return this.id;
  }

  public String getEmail() {
    return email;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public String getPasswordHash() {
    return passwordHash;
  }
}
