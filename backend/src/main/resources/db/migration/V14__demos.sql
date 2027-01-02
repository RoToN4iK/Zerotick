create table demos (
id         bigint generated always as identity primary key,
guest_id   bigint      not null references users (id),
created_at timestamptz not null default now(),
closed_at  timestamptz
);

create index demos_guest_id on demos (guest_id);

create table demo_bots (
demo_id bigint not null references demos (id),
user_id bigint not null references users (id),
primary key (demo_id, user_id)
);

alter table lanes add column demo_id bigint references demos (id);
alter table vehicles add column demo_id bigint references demos (id);

create index lanes_demo_id on lanes (demo_id);
create index vehicles_demo_id on vehicles (demo_id);

-- a demo sells a copy of a car, and the copy shows the same photos
alter table vehicle_photos drop constraint vehicle_photos_object_key_key;
alter table vehicle_photos add unique (vehicle_id, object_key);
