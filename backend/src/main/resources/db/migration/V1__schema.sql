create table lead (
    id bigint primary key,
    name varchar(100) not null,
    masked_phone varchar(10) not null check (masked_phone ~ '^[*]{6}[0-9]{4}$'),
    amount_inr numeric(14,2) not null check (amount_inr > 0),
    source varchar(60) not null,
    status varchar(24) not null check (status in ('NEW','ANSWERED','NO_ANSWER','CALL_BACK','NOT_INTERESTED')),
    interest varchar(8) check (interest in ('HOT','WARM','COLD')),
    opted_out boolean not null,
    follow_up_at timestamptz,
    last_contact_at timestamptz,
    version bigint not null default 0
);

create table call_log (
    id bigint generated always as identity primary key,
    lead_id bigint not null references lead(id),
    request_id uuid unique not null,
    outcome varchar(24) not null check (outcome in ('ANSWERED','NO_ANSWER','CALL_BACK','NOT_INTERESTED')),
    raw_notes text not null,
    summary varchar(300),
    interest varchar(8) check (interest in ('HOT','WARM','COLD')),
    next_action varchar(200),
    follow_up_at timestamptz,
    opted_out boolean not null,
    called_at timestamptz not null
);
create index call_history on call_log(lead_id, called_at desc);
