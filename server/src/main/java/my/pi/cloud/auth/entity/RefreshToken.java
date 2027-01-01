package my.pi.cloud.auth.entity;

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
@Table(name = "refresh_tokens", schema = "cloud")
public class RefreshToken {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private UUID id;

  @Column(nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false, updatable = false)
  private UUID chainId;

  @Column(nullable = false, updatable = false)
  private String tokenHash;

  @Column(nullable = false, updatable = false)
  @Generated(event = EventType.INSERT)
  private Instant createdAt; 
  
  private Instant usedAt;

  @Column(nullable = false, updatable = false)
  private Instant expiresAt;

  private Instant revokedAt;


	public RefreshToken(UUID userId, UUID chainId, String tokenHash, Instant expiresAt) {
    this.userId = userId;
    this.chainId = chainId;
    this.tokenHash = tokenHash;
    this.expiresAt = expiresAt;
  }

  protected RefreshToken() {}

  public boolean isActive() {
    if(Instant.now().isAfter(expiresAt) || revokedAt != null || usedAt != null) return false;
    return true;
  }

  public UUID getId() {
    return id;
  }

  public UUID getUserId() {
    return userId;
  }

  public UUID getChainId() {
    return chainId;
  }

  public String getTokenHash() {
    return tokenHash;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUsedAt() {
    return usedAt;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public Instant getRevokedAt() {
    return revokedAt;
  }

}
