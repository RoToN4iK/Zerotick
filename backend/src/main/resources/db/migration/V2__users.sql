create table users (
id            bigint generated always as identity primary key,
email         varchar(254) not null unique,
password_hash varchar(72)  not null,
display_name  varchar(40)  not null,
role          varchar(16)  not null check (role in ('BUYER', 'SELLER', 'ADMIN')),
is_bot        boolean      not null default false,
blocked       boolean      not null default false,
created_at    timestamptz  not null default now()
);
