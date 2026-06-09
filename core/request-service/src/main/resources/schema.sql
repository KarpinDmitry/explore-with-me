CREATE TABLE IF NOT EXISTS participation_requests
(
    id           BIGSERIAL PRIMARY KEY,
    created      TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    event_id     BIGINT NOT NULL,
    requester_id BIGINT NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    CONSTRAINT uq_participation_request UNIQUE (event_id, requester_id),
    CONSTRAINT chk_request_status CHECK (status IN ('PENDING', 'CONFIRMED', 'REJECTED', 'CANCELED'))
);
