create table lanes (
id             bigint generated always as identity primary key,
yard_id        bigint      not null references yards (id),
name           varchar(80) not null,
starts_at      timestamptz not null,
status         varchar(16) not null check (status in ('SCHEDULED', 'RUNNING', 'PAUSED', 'FINISHED')),
current_lot_id bigint references lots (id),
created_at     timestamptz not null default now()
);

create index lanes_status_starts_at on lanes (status, starts_at);
create index lanes_yard_id on lanes (yard_id);

alter table lots
add lane_id           bigint references lanes (id),
add sequence          integer check (sequence > 0),
add closes_at         timestamptz,
add sold_at           timestamptz,
add approval_deadline timestamptz,
add check ((lane_id is null) = (sequence is null)),
add constraint lots_lane_sequence unique (lane_id, sequence) deferrable initially deferred;
