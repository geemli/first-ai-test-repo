# Dog Friends

Find walking companions for your dog nearby. REST backend made of four Spring Boot services.

## Environments
You need Docker. Each environment has its own Spring profile, compose file and database volume.

| Env | Test data | DB password | Notes |
|---|---|---|---|
| local | yes | public dev value | SQL logging, database on port 5432 |
| test | yes | public dev value | used for automated checks |
| qa | yes | `env/qa.env` | debug logging |
| prod | no | `env/prod.env` | restarts automatically |

```bash
export SEED_PASSWORD=choose-a-password   # local and test
./scripts/up.sh local
./scripts/smoke.sh                        # needs curl and jq
./scripts/seed-check.sh
./scripts/down.sh local
```

For qa and prod first copy `env/<env>.env.example` to `env/<env>.env` and fill it in.
All environments use the same ports, so run one at a time on one machine.

From the IDE: start the database with `./scripts/up.sh local`, stop the service you want to debug,
and run it with `SPRING_PROFILES_ACTIVE=local`. For auth-service also set
`SPRING_FLYWAY_PLACEHOLDERS_SEEDPASSWORD` (the password of the test users).

## Test data
10 users (`user01@example.com` … `user10@example.com`) with 0–5 dogs each, 21 dogs around central Warsaw.
The password is applied when the users are first created.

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
