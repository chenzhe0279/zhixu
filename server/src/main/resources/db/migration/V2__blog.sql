CREATE TABLE blog_profile (
    id TINYINT NOT NULL PRIMARY KEY CHECK (id = 1),
    title VARCHAR(30) NOT NULL,
    author VARCHAR(30) NOT NULL,
    bio VARCHAR(100) NOT NULL,
    about TEXT NOT NULL,
    version INT NOT NULL DEFAULT 0,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO blog_profile (id, title, author, bio, about) VALUES (1, '山页', '林知远', '', '');

-- Mutable working copy. Preserve the first publication time even through withdrawal.
CREATE TABLE blog_posts (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    title VARCHAR(100) NOT NULL,
    summary VARCHAR(240) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    category VARCHAR(24) NOT NULL,
    tags JSON NOT NULL CHECK (JSON_TYPE(tags) = 'ARRAY' AND JSON_LENGTH(tags) <= 6),
    cover VARCHAR(12) NOT NULL CHECK (cover IN ('ridge','coast','forest','night','campus','city')),
    pinned BOOLEAN NOT NULL DEFAULT FALSE,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    first_published_at DATETIME(6),
    INDEX idx_blog_edited (updated_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Public reads use only this table. A withdrawn post no longer has a snapshot.
CREATE TABLE blog_published (
    id BIGINT NOT NULL PRIMARY KEY,
    title VARCHAR(100) NOT NULL,
    summary VARCHAR(240) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    category VARCHAR(24) NOT NULL,
    tags JSON NOT NULL CHECK (JSON_TYPE(tags) = 'ARRAY' AND JSON_LENGTH(tags) <= 6),
    cover VARCHAR(12) NOT NULL CHECK (cover IN ('ridge','coast','forest','night','campus','city')),
    pinned BOOLEAN NOT NULL DEFAULT FALSE,
    version INT NOT NULL,
    published_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    cache_key CHAR(36) NOT NULL,
    CONSTRAINT fk_blog_snapshot FOREIGN KEY (id) REFERENCES blog_posts(id),
    INDEX idx_blog_front (pinned, published_at, id),
    INDEX idx_blog_archive (published_at, id),
    INDEX idx_blog_category (category, pinned, published_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
