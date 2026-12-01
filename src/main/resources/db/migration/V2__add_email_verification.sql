ALTER TABLE users
ADD COLUMN verification_token VARCHAR(255) UNIQUE,
ADD COLUMN verification_token_expiration TIMESTAMP;