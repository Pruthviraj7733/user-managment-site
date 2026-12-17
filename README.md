# Nexora HRMS

Nexora HRMS is a Java 21 employee management application for administrators, HR staff and employees. It ships as a Maven WAR for Tomcat 10.1 with JSP, Jakarta Servlet 6, JSTL and PostgreSQL 17.

## Portals

Sign in at `/login`. The server selects the dashboard and navigation from the account role. Each protected request checks the active account and permissions again.

| Portal | Responsibilities |
| --- | --- |
| Admin | Create, edit, activate, deactivate and delete accounts. Assign roles, configure role permissions, maintain departments and designations, search and export the directory, inspect attendance, login events and the audit log. |
| HR | Onboard and offboard employees, update employment and contact details, assign managers, manage organization data, correct hours, review leave, set balances and download CSV reports. |
| Employee | View a personal dashboard, clock in and out, review hours, apply for leave, track decisions, check login history, edit phone and address and change password. |

All roles have personal settings, password management and login history. Changing a password revokes all sessions. Existing `USER` records retain their IDs and credentials and use the Employee portal. New accounts use `EMPLOYEE`, `HR` or `ADMIN`.

### First session

1. Sign in as the bootstrap administrator. Add departments and designations under **Organization**.
2. In **Team members**, create an active HR account. Provide the initial password securely. **Permissions** controls HR and employee capabilities across each role. Administrator access is fixed.
3. As HR, use **Employees → Onboard employee**. Enter the start date, department, designation and reporting manager. Use **Leave requests** to adjust the employee's available days.
4. As the employee, change the initial password, sign in again and clock in from **Dashboard**. Submit a request from **My leave**. HR can approve or reject each pending request once.
5. To offboard, HR edits the employee and selects **Inactive**. This ends open shifts, revokes sessions and clears their direct reports' manager assignment. Reactivation restores login access. Admin deletion is permanent. Use deactivation to retain the linked personnel history.

### Working time and leave policy

- Time and dates use UTC. A shift belongs to its clock-in date and can cross midnight. Employees may start one shift per date and have one open shift at a time. Weekly hours include the open shift and count shifts starting since Monday.
- HR can add or replace a completed shift by employee and start date. Corrections must finish in the past, span at most 24 hours and avoid overlaps.
- Each employee starts with **20 calendar days**. The balance is a running total managed by HR. Both endpoints count, including holidays and weekends. There is no automatic annual reset. Overlapping pending or approved requests are blocked. Approval deducts days atomically. Rejection leaves the balance unchanged.
- The reports grant allows downloads of attendance, leave applications including reasons, and balances. Grant it only to authorized HR staff. Access events and audited changes are recorded from V2 onward.

## Architecture

```text
Browser → Tomcat / JSP
          CSRF and authentication filters
          AuthServlet and UserServlet
          Access · Directory · Timekeeping · Leave · Reports
          JDBC / HikariCP → PostgreSQL
                              ↑
                    Flyway bootstrap job
```

The application runs as UID/GID 10001 with the restricted database role `nexora_user`. The separate migration process runs Flyway and creates the first administrator if absent. Only the database and migration containers receive database administrator credentials. Sessions use random tokens with hashed values shared through PostgreSQL, so web replicas need no sticky sessions. Passwords use BCrypt. Forms use CSRF tokens and HttpOnly, SameSite cookies.

- `src/main/java/com/nexora` contains controllers, access policy, services, DAO, validation, configuration and health checks.
- `src/main/webapp/WEB-INF/views` holds protected JSPs and shared navigation. Static assets live under `assets`.
- `src/main/resources/db/migration` contains immutable Flyway migrations. `database/init.sql` sets up the restricted role on a fresh PostgreSQL volume.
- `scripts`, `kubernetes` and `monitoring` contain automation, cluster resources and optional alerts.

See [Architecture](docs/architecture.md) for networking, persistence and deployment boundaries.

## Installation

### Prerequisites

- Git, Docker Engine with BuildKit and Compose v2, access to Docker Hub and Maven Central. Allow at least 4 GiB RAM and 10 GiB free disk. The Docker VFS driver may require considerably more space.
- For local Java builds use a full JDK 21 and Maven 3.9. Docker builds include both.
- For automated integration tests install Bash, curl, OpenSSL and Python 3.9 or newer.
- For Kubernetes use kubectl, KIND and an available default StorageClass.

### Start with Docker Compose

```bash
git clone --branch main https://github.com/Pruthviraj7733/user-managment-site.git
cd user-managment-site
chmod a+r database/init.sql
umask 077
cp .env.example .env
```

On first installation, replace all four values in `.env`. Use distinct, strong database passwords and a valid administrator email. The administrator password must contain at least 12 characters and at most 72 UTF-8 bytes. Generate random passwords with `openssl rand -hex 24`. Keep real credentials out of Git.

```bash
docker compose config --quiet
docker compose up -d --build --wait
docker compose ps -a
docker compose logs --tail=60 migrate
bash scripts/smoke-test.sh
```

Open [Nexora HRMS](http://127.0.0.1:8080/login). Use `HTTP_PORT=18080` in `.env` for a different loopback port. The migration service should exit with code 0. The database and web services stay healthy. Use `docker compose down` to stop services while retaining the volume.

### Upgrade an existing installation

Keep the **same Compose project name, volume and credentials**, or the existing Kubernetes PVC and Secret. Keep V1 unchanged. The V2 migration extends the existing users table, adds HRMS tables and preserves users, password hashes and active sessions. The original `ADMIN_EMAIL` is looked up without resetting its password. A new email may create another administrator.

Run the Compose build and startup commands above from the original project directory. Inspect migration logs before allowing traffic. For Kubernetes, run the migration Job before serving the new image. Never remove the database volume, delete the PVC, reset Flyway history or edit an applied migration to resolve an upgrade problem. The supplied upgrade path assumes a Flyway-managed V1 schema. Baseline and clean are disabled.

## Build and test

```bash
java -version
mvn -B -ntp clean verify
docker build -t nexora-app:2.0.0 .
docker run --rm --entrypoint id nexora-app:2.0.0
bash scripts/ci-test.sh nexora-app:2.0.0
```

Maven compiles Java, runs JUnit and creates `target/nexora.war`. The default Docker build runs Maven inside a builder stage. After a successful local `clean verify`, reuse the exploded WAR with `docker build --build-arg ARTIFACT=verified -t nexora-app:2.0.0 .`. The runtime deploys it at the root context.

The CI script generates temporary credentials, starts an isolated Compose project on a dynamic port, runs health checks, the existing login/CRUD suite and the HRMS end-to-end suite, then removes only that project's containers and volumes. Both GitHub Actions and Jenkins invoke the script. The HRMS test changes permissions and creates disposable records. **Never run it against a shared deployment.**

To include the two guarded JDBC tests, create a disposable PostgreSQL database named `userdb_test` with a migration-capable test owner. Export its `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, plus disposable `ADMIN_EMAIL` and `ADMIN_PASSWORD`. From the repository root after packaging, run

```bash
export DB_NAME=userdb_test
java -cp 'target/nexora/WEB-INF/classes:target/nexora/WEB-INF/lib/*' com.nexora.config.Bootstrap
RUN_DB_TESTS=true mvn -B -ntp clean verify
```

## Kubernetes deployment

Use a dedicated KIND cluster. Defaults are cluster `pruthviraj-kind-cluster`, context `kind-pruthviraj-kind-cluster` and namespace `production`. Confirm the active context and storage class. On first deployment copy `kubernetes/secret.example.yaml` to the ignored `kubernetes/secret.yaml`, set permissions to 600 and replace the placeholders.

```bash
kubectl config current-context
kubectl get storageclass
bash scripts/build.sh
bash scripts/deploy.sh
bash scripts/verify.sh
kubectl port-forward --address 127.0.0.1 -n production svc/nexora-service 8080:80
```

The scripts load the image into KIND, provision PostgreSQL and persistent storage, run migrations and roll out two web replicas. Keep the migration and web image tags identical. For a remote cluster, publish an immutable tag to your registry and update both image references. A Deployment rollback leaves the schema in place. Check release compatibility first.

The provided HTTP settings are for loopback use. Before exposing the service, terminate TLS, set `COOKIE_SECURE=true`, configure secret management, login rate limits, access to reports, retention and database recovery. PostgreSQL runs as a single instance. HPA, network policy, ingress and Prometheus rules need their respective controllers or supporting infrastructure. See the [deployment runbook](docs/deployment.md).

## Troubleshooting

| Symptom | Check |
| --- | --- |
| Migration fails | Inspect `docker compose logs db migrate` or `kubectl logs -n production job/nexora-migration`. Check existing passwords, Flyway checksums and privileges. |
| Missing `nexora_user` | Confirm the database process could read `database/init.sql` during initial setup. On an already initialized volume, have the database owner provision missing grants. Restarting alone skips init scripts. |
| Login returns 401 or loops | Verify email, active status, original bootstrap password, cookie settings and HTTPS. Changing environment variables does not reset stored passwords. |
| Request returns 403 | Check assigned role and grants. Reload the form after login to refresh its CSRF token. |
| Readiness returns 503 | Verify database connectivity, migration completion and access to `role_permissions`. Liveness only checks Tomcat. |
| Image or JSP fails | Verify JDK 21, Maven output, disk capacity, Tomcat logs and read permissions on build inputs. |

More diagnostics are in [Troubleshooting](docs/troubleshooting.md).
