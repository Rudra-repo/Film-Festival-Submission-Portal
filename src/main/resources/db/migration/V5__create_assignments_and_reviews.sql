CREATE TABLE review_assignment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    entry_id BIGINT NOT NULL,
    reviewer_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ASSIGNED',
    assigned_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_review_assignment_entry_reviewer UNIQUE (entry_id, reviewer_id),
    CONSTRAINT fk_review_assignment_entry
        FOREIGN KEY (entry_id) REFERENCES film_entry (id),
    CONSTRAINT fk_review_assignment_reviewer
        FOREIGN KEY (reviewer_id) REFERENCES users (id)
);

CREATE INDEX idx_review_assignment_entry_id ON review_assignment (entry_id);
CREATE INDEX idx_review_assignment_reviewer_id ON review_assignment (reviewer_id);
CREATE INDEX idx_review_assignment_status ON review_assignment (status);

CREATE TABLE jury_review (
    id BIGINT NOT NULL AUTO_INCREMENT,
    assignment_id BIGINT NOT NULL,
    score INT NOT NULL,
    notes TEXT,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_jury_review_assignment UNIQUE (assignment_id),
    CONSTRAINT fk_jury_review_assignment
        FOREIGN KEY (assignment_id) REFERENCES review_assignment (id),
    CONSTRAINT chk_jury_review_score CHECK (score >= 1 AND score <= 10)
);
