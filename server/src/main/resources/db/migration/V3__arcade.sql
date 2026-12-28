CREATE TABLE arcade_best (
    account_id BIGINT NOT NULL,
    game VARCHAR(12) NOT NULL CHECK (game IN ('orbit', 'memory', 'merge')),
    score INT NOT NULL CHECK (score BETWEEN 1 AND 10000000),
    PRIMARY KEY (account_id, game),
    CONSTRAINT fk_arcade_account FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
