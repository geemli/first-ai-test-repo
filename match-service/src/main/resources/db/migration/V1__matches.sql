create table matches.dog_like (
    from_dog   uuid        not null,
    to_dog     uuid        not null,
    from_owner uuid        not null,
    created_at timestamptz not null default now(),
    primary key (from_dog, to_dog)
);

create table matches.dog_match (
    id         uuid primary key,
    dog_a      uuid        not null,
    dog_b      uuid        not null,
    owner_a    uuid        not null,
    owner_b    uuid        not null,
    created_at timestamptz not null default now(),
    unique (dog_a, dog_b),
    check (dog_a < dog_b)
);

create table matches.notification (
    id         uuid primary key,
    user_id    uuid        not null,
    match_id   uuid        not null references matches.dog_match (id) on delete cascade,
    my_dog     uuid        not null,
    other_dog  uuid        not null,
    is_read    boolean     not null default false,
    created_at timestamptz not null default now()
);

create index notification_user_idx on matches.notification (user_id, created_at desc);
