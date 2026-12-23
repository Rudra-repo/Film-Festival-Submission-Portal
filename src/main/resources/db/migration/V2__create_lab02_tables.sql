CREATE TABLE filmmaker_profile (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    bio TEXT,
    PRIMARY KEY (id),
    CONSTRAINT uk_filmmaker_profile_email UNIQUE (email)
);

CREATE TABLE filmmaker_profile_tags (
    profile_id BIGINT NOT NULL,
    tag VARCHAR(100) NOT NULL,
    CONSTRAINT fk_filmmaker_profile_tags_profile
        FOREIGN KEY (profile_id) REFERENCES filmmaker_profile (id)
        ON DELETE CASCADE
);

CREATE INDEX idx_filmmaker_profile_tags_tag ON filmmaker_profile_tags (tag);

CREATE TABLE film_entry (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(255) NOT NULL,
    synopsis TEXT,
    owner_id BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_film_entry_owner
        FOREIGN KEY (owner_id) REFERENCES filmmaker_profile (id)
);

CREATE INDEX idx_film_entry_owner_id ON film_entry (owner_id);

CREATE TABLE film_entry_tags (
    entry_id BIGINT NOT NULL,
    tag VARCHAR(100) NOT NULL,
    CONSTRAINT fk_film_entry_tags_entry
        FOREIGN KEY (entry_id) REFERENCES film_entry (id)
        ON DELETE CASCADE
);

CREATE INDEX idx_film_entry_tags_tag ON film_entry_tags (tag);
