# Dog Friends backend

REST backend for finding walking companions for dogs. Spring Boot 4.2, Java 21, Maven monorepo, PostgreSQL + PostGIS.

## Commands
- Build and test (needs Docker): `mvn verify`
- Run an environment: `./scripts/up.sh local|test|qa|prod`
- End-to-end check: `./scripts/smoke.sh`

## Rules
- Services: auth (8081), dog (8082), match (8083), chat (8084). They talk over REST only, forwarding the user's JWT.
- One database, one schema per service. A service never reads another service's schema.
- SQL through `JdbcClient`, migrations through Flyway. Never edit a merged migration, add a new one.
- Never commit secrets: the repository is public.
- Environment-specific properties go to `application-<env>.yml`, common ones to `application.yml`.
- Test data lives in `db/seed` and must never be enabled in prod.
- Never return another user's coordinates.
- Every change goes through a pull request. Extend `scripts/smoke.sh` when you add an endpoint.
