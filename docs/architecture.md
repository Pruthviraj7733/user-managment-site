# Nexora HRMS — Architecture and Request Flows

The three portals share Tomcat controllers, a PostgreSQL connection pool and database-backed sessions. The same WAR runs on Compose and Kubernetes.

## Component map

| Tier | Components | Purpose |
|---|---|---|
| Presentation | JSP, JSTL, HTML, CSS, JS | Browser views, search/filter, client-side CSV |
| Application | Tomcat 10.1, Servlet 6, Auth and CSRF filters | HTTP endpoint routing, login, authorization |
| Business | Access, Directory, Timekeeping, Leave, Reports, UserService, AuthService | User lifecycle, secure password storage, session checks |
| Persistence | UserDAO, Sql, HikariCP, JDBC, PostgreSQL 17 | Parameterized SQL, users and shared sessions |
| Schema management | Flyway + Bootstrap Job | Idempotent versioned migrations and first administrator |
| Runtime | Docker/Compose, Kubernetes/Kind | Immutable image, self-healing, rollout and Services |
| Monitoring | Logback stdout, readiness/liveness, optional PrometheusRule | Reliability and visibility |

## Authentication sequence

1. GET `/login`: CSRF filter issues a 256-bit token cookie and injects the token into the JSP form.
2. POST `/login`: CSRF filter validates token; AuthService normalizes email and verifies BCrypt against PostgreSQL.
3. Successful login: a distinct random 256-bit session token is issued via HttpOnly, SameSite=Strict cookie. Only its SHA-256 hash is saved in `login_sessions`.
4. Every protected request checks database-backed session expiry and current account status, then applies the Access policy for the exact route and method. Employee requests use the authenticated user ID. HR mutations lock and verify the target employee before a write.
5. Logout deletes the session row. Changes to status, role or password revoke sessions through a trigger. Session events remain available after deletion.
6. Either application replica can authenticate a session because state is in shared PostgreSQL.

**Cookie security:** `COOKIE_SECURE=false` is for private HTTP loopback testing only. For HTTPS, use `COOKIE_SECURE=true`. TLS proxy configuration and rate limiting are necessary for internet traffic.

## Kubernetes request flow

```text
Browser / SSH tunnel
    |
kubectl port-forward -> nexora-service:80
    |                      |
    |                 Ready Java Pods x2
    |                    |      |
    |                 JDBC connection pool (max 5 connections per Pod)
    |                    \      /
    |                 postgres-service:5432
    |                        |
    |                PostgreSQL Deployment x1
    |                        |
    |               postgres-pvc (ReadWriteOnce, 2Gi)
    |
Optional: Ingress / Gateway + TLS (not required for lab)
```

### Service discovery

- `nexora-service.production.svc.cluster.local:80` → Tomcat 8080.
- `postgres-service.production.svc.cluster.local:5432` → PostgreSQL 5432.
- The application uses `jdbc:postgresql://postgres-service:5432/userdb`.
- PostgreSQL stays ClusterIP-only.

### Resilience design and limits

- App Deployment desired replicas: 2, RollingUpdate `maxSurge=1` and `maxUnavailable=0`, readiness/startup/liveness probes.
- PostgreSQL: **one** replica, Recreate strategy and PVC. This is a single point of failure.
- A PDB prevents some voluntary evictions if it would drop available app Pods below one; it cannot prevent hardware or container failure.
- An optional HPA can scale app Pods between 2 and 4 using CPU if Metrics Server is available.
- NetworkPolicy support depends on the CNI; default KIND configurations may not enforce it.

## Database schema

`users`: id (identity PK), name, email (unique lower-case), BCrypt hash, role, status, timestamps.

`login_sessions`: SHA-256 hash primary key, foreign key to user, expiration timestamp (indexed).

Flyway creates the schema as PostgreSQL administrator in a one-shot migration Job. PostgreSQL initialization SQL creates a restricted `nexora_user` with default DML/sequence grants for migrated tables. PostgreSQL initialization executes **only when the data directory is empty**. Later schema changes require new Flyway files.

### HRMS migration

V2 adds profile and reporting fields to users, including foreign keys to departments and designations. Reporting lines are checked recursively before assignment. Employee roles share one permissions policy for both USER and EMPLOYEE. The role_permissions table controls individual capabilities. Administrators retain fixed control of account and permission management.

Each mutation and its audit entry share a JDBC transaction. Employee row locks serialize overlapping leave requests and balance decisions. The pending-state condition prevents a second approval. Attendance uses one unique row per employee and UTC work date, with a partial index to prevent concurrent open shifts.

The access_events table records successful logins and session removal. Expired sessions are recorded when cleaned up at a later successful login. The audit_log table identifies the actor and affected records without storing passwords or tokens. Deactivated accounts keep linked histories. Permanent deletion removes the account link from leave and attendance while retaining numeric actor IDs in the event logs.

## Security boundary

- Application runtime: UID/GID 10001, `allowPrivilegeEscalation=false`, dropped Linux capabilities, no Kubernetes API token.
- PostgreSQL: dedicated data PVC and separate application DB credential.
- Secret example file is committed, **actual** `kubernetes/secret.yaml` is Git ignored. Kubernetes native Secrets require additional safeguards for actual production.
- Query parameters use PreparedStatements, rendering uses JSTL escaping, mutations use anti-CSRF token checks.

## Required production upgrades

Plan managed PostgreSQL failover and recovery, TLS, secure cookies, login throttling, retention of audit events and personnel data, external secret management, metrics, tracing, image scanning, capacity tests and migration rollback procedures.
