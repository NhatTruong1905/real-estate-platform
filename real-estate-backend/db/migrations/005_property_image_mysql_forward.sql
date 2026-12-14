-- Additive migration: file contents stay in R2. Run the backfill tool before deploying the new reader.
CREATE TABLE IF NOT EXISTS property_image (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    property_id INT NOT NULL,
    object_key VARCHAR(255) NOT NULL,
    url VARCHAR(255) NOT NULL,
    sort_order INT NOT NULL,
    CONSTRAINT fk_property_image_property FOREIGN KEY (property_id) REFERENCES property(id) ON DELETE CASCADE,
    CONSTRAINT uk_property_image_key UNIQUE (property_id, object_key),
    CONSTRAINT uk_property_image_order UNIQUE (property_id, sort_order),
    CONSTRAINT ck_property_image_order CHECK (sort_order >= 0)
);
CREATE INDEX ix_property_image_url ON property_image(url);
