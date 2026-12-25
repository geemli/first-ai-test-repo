create table auth.app_user (
    id            uuid primary key,
    email         text        not null unique,
    password_hash text        not null,
    display_name  text        not null,
    role          text        not null check (role in ('USER', 'ADMIN')),
    blocked       boolean     not null default false,
    created_at    timestamptz not null default now()
);
