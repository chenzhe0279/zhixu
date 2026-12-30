CREATE TABLE practice_progress (
    account_id BIGINT NOT NULL,
    problem_id VARCHAR(40) NOT NULL,
    favorite BOOLEAN NOT NULL DEFAULT FALSE,
    notes VARCHAR(4000) NOT NULL DEFAULT '',
    solved BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (account_id, problem_id),
    FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE
);

CREATE TABLE practice_submissions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    problem_id VARCHAR(40) NOT NULL,
    language VARCHAR(12) NOT NULL,
    source TEXT NOT NULL,
    verdict VARCHAR(20) NOT NULL,
    passed INT NOT NULL,
    total INT NOT NULL,
    submitted_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX practice_history (account_id, problem_id, id),
    FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE
);
