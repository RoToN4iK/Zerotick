create table yards (
id      bigint generated always as identity primary key,
name    varchar(80) not null,
city    varchar(60) not null,
country varchar(2)  not null
);

insert into yards (name, city, country)
values ('Bratislava Port', 'Bratislava', 'SK'),
       ('Košice East', 'Košice', 'SK'),
       ('Brno South', 'Brno', 'CZ');
