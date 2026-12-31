ALTER TABLE image
    ADD COLUMN uploaded_by_id INTEGER;

ALTER TABLE image
    ADD CONSTRAINT fk_image_uploaded_by
    FOREIGN KEY (uploaded_by_id)
    REFERENCES users(id);

CREATE INDEX idx_image_uploaded_by
    ON image(uploaded_by_id);