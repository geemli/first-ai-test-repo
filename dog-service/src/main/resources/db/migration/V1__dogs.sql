create extension if not exists postgis with schema public;

create table dogs.dog (
    id          uuid primary key,
    owner_id    uuid             not null,
    name        text             not null,
    breed       text             not null,
    birth_date  date             not null,
    sex         text             not null check (sex in ('MALE', 'FEMALE')),
    description text,
    photo_url   text,
    location    public.geography(Point, 4326) not null,
    walk_from   time,
    walk_to     time
);

create index dog_owner_idx on dogs.dog (owner_id);
create index dog_location_idx on dogs.dog using gist (location);
