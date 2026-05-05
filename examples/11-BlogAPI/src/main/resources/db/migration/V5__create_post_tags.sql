CREATE TABLE post_tags (
    id         BIGINT       AUTO_INCREMENT PRIMARY KEY,
    post_id    BINARY(16)   NOT NULL,
    tag_id     BIGINT       NOT NULL,
    created_at TIMESTAMP    NOT NULL,
    CONSTRAINT fk_post_tags_post FOREIGN KEY (post_id) REFERENCES posts(id) ON DELETE CASCADE,
    CONSTRAINT fk_post_tags_tag  FOREIGN KEY (tag_id)  REFERENCES tags(id)  ON DELETE CASCADE,
    UNIQUE KEY uk_post_tags_post_tag (post_id, tag_id)
);

CREATE INDEX idx_post_tags_post_id ON post_tags(post_id);
CREATE INDEX idx_post_tags_tag_id  ON post_tags(tag_id);
