CREATE TABLE rpg_characters (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    name VARCHAR(24) NOT NULL,
    vision VARCHAR(240) NOT NULL,
    UNIQUE (account_id, name),
    FOREIGN KEY (account_id) REFERENCES accounts(id) ON DELETE CASCADE
);

CREATE TABLE rpg_bosses (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    character_id BIGINT NOT NULL,
    title VARCHAR(80) NOT NULL,
    FOREIGN KEY (character_id) REFERENCES rpg_characters(id) ON DELETE CASCADE
);

CREATE TABLE rpg_stages (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    boss_id BIGINT NOT NULL,
    title VARCHAR(80) NOT NULL,
    FOREIGN KEY (boss_id) REFERENCES rpg_bosses(id) ON DELETE CASCADE
);

CREATE TABLE rpg_tasks (
    task_id BIGINT PRIMARY KEY,
    stage_id BIGINT NOT NULL,
    category VARCHAR(16) NOT NULL,
    important BOOLEAN NOT NULL,
    urgent BOOLEAN NOT NULL,
    FOREIGN KEY (task_id) REFERENCES planner_tasks(id) ON DELETE CASCADE,
    FOREIGN KEY (stage_id) REFERENCES rpg_stages(id) ON DELETE CASCADE
);

CREATE TABLE rpg_habits (
    habit_id BIGINT PRIMARY KEY,
    character_id BIGINT NOT NULL,
    category VARCHAR(16) NOT NULL,
    FOREIGN KEY (habit_id) REFERENCES planner_habits(id) ON DELETE CASCADE,
    FOREIGN KEY (character_id) REFERENCES rpg_characters(id) ON DELETE CASCADE
);

CREATE TABLE rpg_reviews (
    character_id BIGINT NOT NULL,
    week_start DATE NOT NULL,
    keep_text VARCHAR(1000) NOT NULL,
    improve_text VARCHAR(1000) NOT NULL,
    stop_text VARCHAR(1000) NOT NULL,
    start_text VARCHAR(1000) NOT NULL,
    PRIMARY KEY (character_id, week_start),
    FOREIGN KEY (character_id) REFERENCES rpg_characters(id) ON DELETE CASCADE
);
