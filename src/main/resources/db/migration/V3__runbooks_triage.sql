-- Phase 2: runbooks + chunks (fallback vector store: embedding JSON in text,
-- cosine in app; no pgvector extension needed on free-tier PostgreSQL) + triage results.
create table runbooks (
  id uuid primary key,
  slug varchar(80) not null unique,
  title varchar(180) not null,
  service varchar(80) not null,
  created_at timestamptz not null
);
create table runbook_chunks (
  id uuid primary key,
  runbook_id uuid not null references runbooks(id) on delete cascade,
  section varchar(180) not null,
  content varchar(4000) not null,
  embedding varchar(20000) not null,
  embedding_model varchar(80) not null
);
create index idx_chunk_runbook on runbook_chunks(runbook_id);
create table triage_results (
  id uuid primary key,
  incident_id uuid not null references incidents(id) on delete cascade,
  summary varchar(2000) not null,
  probable_cause varchar(2000) not null,
  suggested_severity varchar(16) not null check (suggested_severity in ('LOW','MEDIUM','HIGH','CRITICAL')),
  suggested_actions varchar(4000) not null,
  citations varchar(8000) not null,
  provider varchar(120) not null,
  created_at timestamptz not null,
  created_by varchar(120)
);
create index idx_triage_incident_time on triage_results(incident_id, created_at);
