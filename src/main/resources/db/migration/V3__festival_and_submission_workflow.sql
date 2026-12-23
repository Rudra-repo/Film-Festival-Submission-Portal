CREATE TABLE festival (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    submission_deadline TIMESTAMP(6) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id)
);

ALTER TABLE film_entry ADD COLUMN festival_id BIGINT NULL;
ALTER TABLE film_entry ADD COLUMN screening_url VARCHAR(1024) NULL;
ALTER TABLE film_entry ADD COLUMN poster_url VARCHAR(1024) NULL;
ALTER TABLE film_entry ADD COLUMN status VARCHAR(32) NOT NULL DEFAULT 'DRAFT';
ALTER TABLE film_entry ADD COLUMN submitted_at TIMESTAMP(6) NULL;

ALTER TABLE film_entry
    ADD CONSTRAINT fk_film_entry_festival
        FOREIGN KEY (festival_id) REFERENCES festival (id);

CREATE INDEX idx_film_entry_festival_id ON film_entry (festival_id);
CREATE INDEX idx_film_entry_status ON film_entry (status);
