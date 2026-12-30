CREATE TABLE refresh_tokens (
  id uuid DEFAULT uuidv7() PRIMARY KEY,
  user_id uuid NOT NULL,
  chain_id uuid NOT NULL,
  token_hash TEXT NOT NULL CONSTRAINT token_hash_unique UNIQUE,
  created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
  used_at timestamptz,
  expires_at timestamptz NOT NULL ,
  revoked_at timestamptz,

  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX refresh_tokens_user_id_index ON refresh_tokens(user_id);
CREATE INDEX refresh_tokens_chain_id_index ON refresh_tokens(chain_id);

