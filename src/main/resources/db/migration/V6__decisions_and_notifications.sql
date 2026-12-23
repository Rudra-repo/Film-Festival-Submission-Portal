ALTER TABLE jury_review ADD COLUMN locked BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE jury_review ADD COLUMN locked_at TIMESTAMP(6) NULL;

CREATE TABLE decision (
    id BIGINT NOT NULL AUTO_INCREMENT,
    entry_id BIGINT NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    remarks TEXT,
    publication_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    decided_by_id BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    published_at TIMESTAMP(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_decision_entry UNIQUE (entry_id),
    CONSTRAINT fk_decision_entry
        FOREIGN KEY (entry_id) REFERENCES film_entry (id),
    CONSTRAINT fk_decision_organizer
        FOREIGN KEY (decided_by_id) REFERENCES users (id)
);

CREATE INDEX idx_decision_publication_status ON decision (publication_status);
CREATE INDEX idx_decision_decided_by_id ON decision (decided_by_id);

CREATE TABLE notification (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT NOT NULL,
    decision_id BIGINT NOT NULL,
    type VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    message TEXT NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL,
    read_at TIMESTAMP(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_notification_decision_recipient UNIQUE (decision_id, recipient_id),
    CONSTRAINT fk_notification_recipient
        FOREIGN KEY (recipient_id) REFERENCES users (id),
    CONSTRAINT fk_notification_decision
        FOREIGN KEY (decision_id) REFERENCES decision (id)
);

CREATE INDEX idx_notification_recipient_read ON notification (recipient_id, is_read);
