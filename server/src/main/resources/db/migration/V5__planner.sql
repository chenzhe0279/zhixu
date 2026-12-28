CREATE TABLE planner_tasks (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    title VARCHAR(120) NOT NULL,
    due_date DATE,
    priority TINYINT NOT NULL,
    done BOOLEAN NOT NULL DEFAULT FALSE,
    version INT NOT NULL DEFAULT 0,
    FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE,
    CHECK (priority BETWEEN 1 AND 3)
);

CREATE TABLE planner_habits (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    title VARCHAR(60) NOT NULL,
    start_date DATE NOT NULL,
    archived_on DATE,
    FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE
);

CREATE TABLE planner_checks (
    habit_id BIGINT NOT NULL,
    check_day DATE NOT NULL,
    PRIMARY KEY (habit_id, check_day),
    FOREIGN KEY (habit_id) REFERENCES planner_habits(id) ON DELETE CASCADE
);
