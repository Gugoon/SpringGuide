CREATE TABLE tags (
    id         BIGINT       AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(50)  NOT NULL,
    created_at TIMESTAMP    NOT NULL,
    UNIQUE KEY uk_tags_name (name)
);
