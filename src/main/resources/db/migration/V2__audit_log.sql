create table audit_log (
  id uuid primary key,
  incident_id uuid,
  actor varchar(120) not null,
  action varchar(60) not null,
  detail varchar(1000) not null,
  created_at timestamptz not null
);
create index idx_audit_incident_time on audit_log(incident_id, created_at);
