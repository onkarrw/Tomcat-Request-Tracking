-- mini-analytics: reference SQL for PostgreSQL
-- Run after creating a database (e.g. CREATE DATABASE analytics;)
-- Aligns with JPA entities (sites, events) and repository query patterns.

-- ---------------------------------------------------------------------------
-- Schema (equivalent to what Hibernate builds with ddl-auto=update)
-- ---------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS sites (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS events (
    id                 UUID PRIMARY KEY,
    event_type         VARCHAR(128) NOT NULL,
    user_id            VARCHAR(255) NOT NULL,
    event_timestamp    TIMESTAMPTZ NOT NULL,
    http_method        VARCHAR(16),
    http_request_uri   VARCHAR(2048),
    http_query_string  TEXT,
    http_status        INTEGER,
    http_duration_ms   BIGINT,
    http_context_path  VARCHAR(255),
    http_remote_addr   VARCHAR(64)
);

CREATE INDEX IF NOT EXISTS idx_events_event_type ON events (event_type);
CREATE INDEX IF NOT EXISTS idx_events_timestamp ON events (event_timestamp);
CREATE INDEX IF NOT EXISTS idx_events_http_status ON events (http_status);

-- ---------------------------------------------------------------------------
-- Migrating an existing `events` table (add Tomcat / HTTP columns)
-- ---------------------------------------------------------------------------

-- ALTER TABLE events ADD COLUMN IF NOT EXISTS http_method VARCHAR(16);
-- ALTER TABLE events ADD COLUMN IF NOT EXISTS http_request_uri VARCHAR(2048);
-- ALTER TABLE events ADD COLUMN IF NOT EXISTS http_query_string TEXT;
-- ALTER TABLE events ADD COLUMN IF NOT EXISTS http_status INTEGER;
-- ALTER TABLE events ADD COLUMN IF NOT EXISTS http_duration_ms BIGINT;
-- ALTER TABLE events ADD COLUMN IF NOT EXISTS http_context_path VARCHAR(255);
-- ALTER TABLE events ADD COLUMN IF NOT EXISTS http_remote_addr VARCHAR(64);
-- CREATE INDEX IF NOT EXISTS idx_events_http_status ON events (http_status);

-- ---------------------------------------------------------------------------
-- Queries implied by Spring Data JPA (EventRepository)
-- ---------------------------------------------------------------------------

-- long countByEventType(String eventType);
-- SELECT COUNT(*) FROM events WHERE event_type = ?;

-- long countByEventTypeAndTimestampAfter(String eventType, Instant after);
-- SELECT COUNT(*) FROM events WHERE event_type = ? AND event_timestamp > ?;

-- ---------------------------------------------------------------------------
-- Useful ad-hoc examples (not called from code as-is)
-- ---------------------------------------------------------------------------

-- INSERT INTO sites (name, created_at) VALUES ('demo-site', NOW());

-- INSERT INTO events (id, event_type, user_id, event_timestamp)
-- VALUES (gen_random_uuid(), 'PAGE_CLICK', 'user-1', NOW());

-- Tomcat rows (event_type = 'TOMCAT_HTTP'): use http_* columns for method, URI, status, duration, etc.

-- SELECT event_type, COUNT(*) AS cnt FROM events GROUP BY event_type ORDER BY cnt DESC;

-- SELECT * FROM events WHERE event_type = 'TOMCAT_HTTP' ORDER BY event_timestamp DESC LIMIT 100;

-- SELECT http_status, COUNT(*) FROM events WHERE event_type = 'TOMCAT_HTTP' GROUP BY http_status;

-- SELECT * FROM events WHERE event_timestamp > NOW() - INTERVAL '1 day' ORDER BY event_timestamp DESC LIMIT 100;
