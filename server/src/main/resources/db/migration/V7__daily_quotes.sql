CREATE TABLE daily_quotes (
    quote_day DATE PRIMARY KEY,
    theme VARCHAR(16) NOT NULL,
    first_line VARCHAR(32) NOT NULL,
    second_line VARCHAR(32) NOT NULL
);
