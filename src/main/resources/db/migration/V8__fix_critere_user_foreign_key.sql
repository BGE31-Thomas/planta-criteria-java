ALTER TABLE critere
    DROP CONSTRAINT fk_7f6a8053a76ed395;

ALTER TABLE critere
    ADD CONSTRAINT fk_critere_users
    FOREIGN KEY (user_id)
    REFERENCES users(id);