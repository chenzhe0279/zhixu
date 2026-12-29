CREATE TABLE earth_lives (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    name VARCHAR(16) NOT NULL,
    home VARCHAR(16) NOT NULL,
    talent VARCHAR(16) NOT NULL,
    choices VARCHAR(21) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX earth_lives_account (account_id, updated_at),
    FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE
);
