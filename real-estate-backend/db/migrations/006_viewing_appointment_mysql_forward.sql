CREATE TABLE IF NOT EXISTS viewing_appointment (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    property_id INT NOT NULL,
    seller_id INT NOT NULL,
    customer_id INT NOT NULL,
    message_id INT NOT NULL,
    scheduled_at TIMESTAMP(6) NOT NULL,
    origin VARCHAR(10) NOT NULL,
    status VARCHAR(16) NOT NULL,
    note VARCHAR(1000),
    CONSTRAINT fk_viewing_property FOREIGN KEY (property_id) REFERENCES property(id) ON DELETE CASCADE,
    CONSTRAINT fk_viewing_seller FOREIGN KEY (seller_id) REFERENCES user(id) ON DELETE CASCADE,
    CONSTRAINT fk_viewing_customer FOREIGN KEY (customer_id) REFERENCES user(id) ON DELETE CASCADE,
    CONSTRAINT fk_viewing_message FOREIGN KEY (message_id) REFERENCES interaction(id) ON DELETE CASCADE,
    CONSTRAINT uk_viewing_message UNIQUE (message_id),
    INDEX ix_viewing_pair (property_id, customer_id, scheduled_at)
);
