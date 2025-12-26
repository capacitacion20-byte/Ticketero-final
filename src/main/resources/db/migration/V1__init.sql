CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE executives (
  id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
  name TEXT NOT NULL,
  module TEXT,
  status TEXT,
  avg_service_seconds INT DEFAULT 0,
  created_at TIMESTAMP WITH TIME ZONE DEFAULT now()
);

CREATE TABLE tickets (
  id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
  ticket_number TEXT UNIQUE NOT NULL,
  rut_hash TEXT,
  queue_type TEXT NOT NULL,
  status TEXT NOT NULL,
  estimated_seconds INT,
  assigned_exec_id UUID REFERENCES executives(id),
  created_at TIMESTAMP WITH TIME ZONE DEFAULT now(),
  updated_at TIMESTAMP WITH TIME ZONE DEFAULT now()
);

CREATE INDEX idx_tickets_queue_status_created ON tickets (queue_type, status, created_at);

CREATE TABLE events (
  id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
  ticket_id UUID,
  event_type TEXT,
  payload JSONB,
  actor TEXT,
  created_at TIMESTAMP WITH TIME ZONE DEFAULT now()
);

CREATE TABLE message_records (
  id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
  ticket_id UUID,
  message_type TEXT,
  status TEXT,
  retries INT DEFAULT 0,
  last_error TEXT,
  created_at TIMESTAMP WITH TIME ZONE DEFAULT now()
);

CREATE INDEX idx_message_records_ticket ON message_records(ticket_id);
