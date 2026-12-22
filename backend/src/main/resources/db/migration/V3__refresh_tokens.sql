create table refresh_tokens (
id         bigint generated always as identity primary key,
user_id    bigint      not null references users (id) on delete cascade,
token_hash varchar(64) not null unique,
expires_at timestamptz not null,
created_at timestamptz not null default now()
);

create index refresh_tokens_user_id on refresh_tokens (user_id);
