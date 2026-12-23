CREATE TABLE cancelled_dining_sessions(guest TEXT PRIMARY KEY,table_id BIGINT NOT NULL REFERENCES tables(id),table_label TEXT NOT NULL,closed_at BIGINT NOT NULL);
CREATE INDEX cancelled_dining_sessions_closed_idx ON cancelled_dining_sessions(closed_at);
