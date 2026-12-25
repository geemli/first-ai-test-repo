# Dog Friends

Find walking companions for your dog nearby. REST backend made of four Spring Boot services.

## Run
You need Docker.

```bash
docker compose up -d --build
./scripts/smoke.sh        # needs curl and jq
```

To create an administrator, set `ADMIN_EMAIL` and `ADMIN_PASSWORD` before `docker compose up`.

## Test data
10 users (`user01@example.com` … `user10@example.com`) with 0–5 dogs each, 21 dogs around central Warsaw.

```bash
export SEED_PASSWORD=choose-a-password
docker compose -f compose.yaml -f compose.seed.yaml up -d --build
./scripts/seed-check.sh
```

The password is applied when the users are first created. To start over: `docker compose down -v`.

## API
All endpoints except registration, login and JWKS need `Authorization: Bearer <token>`.

| Service | Port | Endpoints |
|---|---|---|
| auth | 8081 | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/users/me`, `GET /api/admin/users`, `POST /api/admin/users/{id}/block`, `POST /api/admin/users/{id}/unblock`, `GET /.well-known/jwks.json` |
| dog | 8082 | `POST /api/dogs`, `GET /api/dogs/mine`, `GET/PUT/DELETE /api/dogs/{id}`, `GET /api/dogs/nearby?dogId=&radiusKm=&limit=` |
| match | 8083 | `POST /api/likes`, `GET /api/matches`, `GET/DELETE /api/matches/{id}`, `GET /api/notifications?unreadOnly=`, `POST /api/notifications/{id}/read` |
| chat | 8084 | `GET/POST /api/chats/{matchId}/messages` |

## Known limitations
- The signing key is generated on start: restarting auth-service invalidates tokens.
- Blocking a user stops new logins, but an issued token stays valid for up to 1 hour.
- Deleting a dog does not delete its matches.
- No rate limiting on login.
- Photos are links only. Upload is not implemented.
