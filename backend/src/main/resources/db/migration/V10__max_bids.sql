create table max_bids
(
  id         bigint generated always as identity primary key,
  lot_id     bigint         not null references lots (id),
  bidder_id  bigint         not null references users (id),
  max_amount numeric(12, 2) not null check (max_amount > 0),
  status     varchar(16)    not null check (status in ('ACTIVE', 'EXHAUSTED', 'CANCELED', 'OUTBID')),
  created_at timestamptz    not null default now()
);

create unique index max_bids_one_active on max_bids (lot_id, bidder_id) where status = 'ACTIVE';
create index max_bids_lot_id on max_bids (lot_id, status);
create index max_bids_bidder_id on max_bids (bidder_id, id desc);
