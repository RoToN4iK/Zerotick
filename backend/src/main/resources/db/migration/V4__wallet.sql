create table wallets (
user_id        bigint primary key references users (id),
deposit        numeric(12, 2) not null check (deposit >= 0),
reserved       numeric(12, 2) not null default 0 check (reserved >= 0),
self_deposited numeric(12, 2) not null default 0 check (self_deposited >= 0),
version        bigint         not null default 0
);

create table wallet_ledger (
id             bigint generated always as identity primary key,
user_id        bigint         not null references users (id),
lot_id         bigint,
type           varchar(16)    not null check (type in ('DEPOSIT', 'RESERVE', 'RELEASE', 'CAPTURE')),
deposit_source varchar(16) check (deposit_source in ('SIGNUP', 'SELF', 'ADMIN', 'BOT_REFILL')),
amount         numeric(12, 2) not null check (amount > 0),
created_at     timestamptz    not null default now(),
check ((type = 'DEPOSIT') = (deposit_source is not null))
);

create index wallet_ledger_user_id on wallet_ledger (user_id, id desc);

insert into wallets (user_id, deposit)
select id, 2000 from users;

insert into wallet_ledger (user_id, type, deposit_source, amount)
select id, 'DEPOSIT', 'SIGNUP', 2000 from users;
