create table vehicle_photos (
id          bigint generated always as identity primary key,
vehicle_id  bigint       not null references vehicles (id),
object_key  varchar(100) not null unique,
position    integer      not null check (position >= 0),
uploaded_at timestamptz  not null default now(),
unique (vehicle_id, position)
);
