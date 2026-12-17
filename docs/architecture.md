# Nexora — Architecture and Request Flows

## Fundamentals: what, why, when, how

**What:** A three-tier Java user management web application (presentation, business logic, persistence).  
**Why:** Learn real deployment boundaries, security basics, stateful-vs-stateless separation and Kubernetes operations.  
**When:** Docker Compose for local validation; KIND for container orchestration labs; managed PostgreSQL/EKS for future HA design.  
**How:** JSP/Tomcat → Servlets and Services → JDBC/HikariCP → PostgreSQL with independently deployed runtime containers.

## Component map

| Tier | Components | Purpose |
|---|---|---|
| Presentation | JSP, JSTL, HTML, CSS, JS | Browser views, search/filter, client-side CSV |
| Application | Tomcat 10.1, Servlet 6, Auth and CSRF filters | HTTP endpoint routing, login, authorization |
| Business | UserService, AuthService, validation, BCrypt | User lifecycle, secure password storage, session checks |
| Persistence | UserDAO, HikariCP, JDBC, PostgreSQL 17 | Parameterized SQL, users and shared sessions |
| Schema management | Flyway + Bootstrap Job | Idempotent versioned migrations and first administrator |
| Runtime | Docker/Compose, Kubernetes/Kind | Immutable image, self-healing, rollout and Services |
| Monitoring | Logback stdout, readiness/liveness, optional PrometheusRule | Reliability and visibility |

## Authentication sequence

1. GET `/login`: CSRF filter issues a 256-bit token cookie and injects the token into the JSP form.
2. POST `/login`: CSRF filter validates token; AuthService normalizes email and verifies BCrypt against PostgreSQL.
3. Successful login: a distinct random 256-bit session token is issued via HttpOnly, SameSite=Strict cookie. Only its SHA-256 hash is saved in `login_sessions`.
4. Every protected request checks database-backed session expiry and current account status, then applies ADMIN authorization for `/users*`.
5. Logout deletes the session row. Password change removes all rows for that user.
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

## Security boundary

- Application runtime: UID/GID 10001, `allowPrivilegeEscalation=false`, dropped Linux capabilities, no Kubernetes API token.
- PostgreSQL: dedicated data PVC and separate application DB credential.
- Secret example file is committed, **actual** `kubernetes/secret.yaml` is Git ignored. Kubernetes native Secrets require additional safeguards for actual production.
- Query parameters use PreparedStatements, rendering uses JSTL escaping, mutations use anti-CSRF token checks.

## Required production upgrades

Managed/HA PostgreSQL with backups and point-in-time recovery; TLS and secure cookies; login throttling; audit logging; secrets manager; external app monitoring and tracing; automated image scanning/signing; integration and browser tests; high-availability planning, capacity tests and migration rollback procedures.
