create table chat.message (
    id        bigint generated always as identity primary key,
    match_id  uuid        not null,
    sender_id uuid        not null,
    body      text        not null,
    sent_at   timestamptz not null default now()
);

create index message_match_idx on chat.message (match_id, id);
