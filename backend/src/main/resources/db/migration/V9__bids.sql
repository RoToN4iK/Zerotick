create table bids (
id         bigint generated always as identity primary key,
lot_id     bigint         not null references lots (id),
bidder_id  bigint         not null references users (id),
amount     numeric(12, 2) not null check (amount > 0),
source     varchar(16)    not null check (source in ('MANUAL', 'PROXY')),
created_at timestamptz    not null default now()
);

create index bids_lot_id on bids (lot_id, id desc);
create index bids_bidder_id on bids (bidder_id, id desc);
