-- Test data for local development. Applied only with compose.seed.yaml.
-- user01..user10@example.com, password from SEED_PASSWORD.
create extension if not exists pgcrypto with schema public;

insert into auth.app_user (id, email, password_hash, display_name, role)
select id, email, public.crypt('${seedpassword}', public.gen_salt('bf', 10)), name, 'USER'
from (values
    ('00000000-0000-4000-8000-000000000001'::uuid, 'user01@example.com', 'Анна'),
    ('00000000-0000-4000-8000-000000000002'::uuid, 'user02@example.com', 'Борис'),
    ('00000000-0000-4000-8000-000000000003'::uuid, 'user03@example.com', 'Вера'),
    ('00000000-0000-4000-8000-000000000004'::uuid, 'user04@example.com', 'Глеб'),
    ('00000000-0000-4000-8000-000000000005'::uuid, 'user05@example.com', 'Дарья'),
    ('00000000-0000-4000-8000-000000000006'::uuid, 'user06@example.com', 'Егор'),
    ('00000000-0000-4000-8000-000000000007'::uuid, 'user07@example.com', 'Жанна'),
    ('00000000-0000-4000-8000-000000000008'::uuid, 'user08@example.com', 'Захар'),
    ('00000000-0000-4000-8000-000000000009'::uuid, 'user09@example.com', 'Ирина'),
    ('00000000-0000-4000-8000-000000000010'::uuid, 'user10@example.com', 'Кирилл')
) as seed (id, email, name)
on conflict do nothing;
