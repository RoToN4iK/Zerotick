create table vehicles (
id               bigint generated always as identity primary key,
seller_id        bigint      not null references users (id),
vin              varchar(17) not null unique,
make             varchar(40) not null,
model            varchar(60) not null,
year             integer     not null check (year between 1900 and 2100),
body_type        varchar(80),
engine           varchar(80),
fuel             varchar(80),
transmission     varchar(80),
drive            varchar(80),
odometer_km      integer     not null check (odometer_km >= 0),
primary_damage   varchar(20) not null,
secondary_damage varchar(20),
title_type       varchar(20) not null check (title_type in ('CLEAN', 'SALVAGE', 'NON_REPAIRABLE')),
has_keys         boolean     not null,
run_and_drive    boolean     not null,
yard_id          bigint      not null references yards (id),
created_at       timestamptz not null default now(),
check (primary_damage in ('FRONT_END', 'REAR_END', 'SIDE', 'ALL_OVER', 'ROLLOVER', 'HAIL', 'WATER_FLOOD', 'BURN', 'MECHANICAL', 'UNDERCARRIAGE', 'VANDALISM', 'MINOR_DENTS')),
check (secondary_damage in ('FRONT_END', 'REAR_END', 'SIDE', 'ALL_OVER', 'ROLLOVER', 'HAIL', 'WATER_FLOOD', 'BURN', 'MECHANICAL', 'UNDERCARRIAGE', 'VANDALISM', 'MINOR_DENTS'))
);

create index vehicles_make_model_year on vehicles (make, model, year);
create index vehicles_seller_id on vehicles (seller_id);
create index vehicles_yard_id on vehicles (yard_id);
