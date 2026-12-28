CREATE TABLE accounts (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(40) UNIQUE NOT NULL,
    display_name VARCHAR(40) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    access_role VARCHAR(16) NOT NULL CHECK (access_role IN ('ADMIN','STAFF','VIEWER')),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE classes (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(60) NOT NULL UNIQUE,
    major VARCHAR(60) NOT NULL,
    grade INT NOT NULL,
    advisor VARCHAR(40) NOT NULL,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_class_grade (grade)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE students (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    student_no VARCHAR(24) UNIQUE NOT NULL,
    name VARCHAR(40) NOT NULL,
    gender CHAR(1) NOT NULL CHECK (gender IN ('男','女')),
    class_id BIGINT NOT NULL,
    status VARCHAR(10) NOT NULL CHECK (status IN ('在读','休学','毕业','退学')),
    phone VARCHAR(20),
    email VARCHAR(100),
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_student_class FOREIGN KEY (class_id) REFERENCES classes(id),
    INDEX idx_class_status (class_id, status),
    INDEX idx_student_status (status, id),
    INDEX idx_student_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE courses (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(24) NOT NULL,
    name VARCHAR(60) NOT NULL,
    term VARCHAR(20) NOT NULL,
    teacher VARCHAR(40) NOT NULL,
    credits DECIMAL(4,1) NOT NULL CHECK (credits > 0),
    capacity INT NOT NULL CHECK (capacity BETWEEN 1 AND 500),
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_course_term (term,code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE enrollments (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    course_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    score DECIMAL(4,1) CHECK (score BETWEEN 0 AND 100),
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_course FOREIGN KEY (course_id) REFERENCES courses(id),
    CONSTRAINT fk_student FOREIGN KEY (student_id) REFERENCES students(id),
    UNIQUE KEY uq_registration (course_id,student_id),
    INDEX idx_transcript (student_id,course_id),
    INDEX idx_grades (course_id,score)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE audit_log (
    id BIGINT NOT NULL PRIMARY KEY AUTO_INCREMENT,
    actor VARCHAR(40) NOT NULL,
    action VARCHAR(60) NOT NULL,
    detail VARCHAR(512) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_log_actor (actor,id),
    INDEX idx_log_time (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Version for aggregate caches. Updated atomically with every domain write.
CREATE TABLE registry_state (
    id TINYINT NOT NULL PRIMARY KEY,
    revision BIGINT NOT NULL DEFAULT 0,
    instance_key CHAR(36) NOT NULL
) ENGINE=InnoDB;
INSERT INTO registry_state (id,instance_key) VALUES (1,UUID());
