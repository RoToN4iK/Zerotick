create table lots (
id            bigint generated always as identity primary key,
vehicle_id    bigint         not null references vehicles (id),
starting_bid  numeric(12, 2) not null check (starting_bid >= 1),
reserve_price numeric(12, 2) check (reserve_price >= starting_bid),
status        varchar(16)    not null check (status in ('DRAFT', 'LISTED', 'PRE_BIDDING', 'LIVE', 'ON_APPROVAL', 'SOLD', 'PAID', 'NOT_SOLD', 'CANCELED')),
current_bid   numeric(12, 2),
leader_id     bigint references users (id),
price         numeric(12, 2) generated always as (coalesce(current_bid, starting_bid)) stored,
version       bigint         not null default 0,
created_at    timestamptz    not null default now()
);

create unique index lots_one_per_vehicle on lots (vehicle_id) where status <> 'CANCELED';
create index lots_status on lots (status);
create index lots_price on lots (price);

alter table wallet_ledger
  add foreign key (lot_id) references lots (id);
