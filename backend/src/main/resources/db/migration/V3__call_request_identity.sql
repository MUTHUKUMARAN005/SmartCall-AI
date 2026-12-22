alter table call_log alter column next_action type varchar(240);
alter table call_log add column request_hash varchar(64);
