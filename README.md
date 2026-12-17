# NEXORA — User Management Portal

**Java 21 • Jakarta Servlet 6 • Tomcat 10.1 • PostgreSQL 17 • Maven • Docker • Kubernetes • KIND • Jenkins**

Nexora is a three-tier, production-style user-management learning application designed to demonstrate the **full lifecycle of a Java workload**: development, secure authentication, database schema migrations, container builds, orchestration, readiness checks, persistent storage, observability, deployment, rollback and troubleshooting.

> **Status:** Source implementation and deployment recipes are provided. This is a **learning environment**, not an independently certified zero-defect or production-secure application. Run the tests and browser checks below before relying on it. Kubernetes uses **one PostgreSQL replica** (not HA). All credentials are local-only placeholders, never committed.

## 1. Features

| Feature | Implementation |
|---|---|
| Login/logout | BCrypt-verified passwords, random 256-bit session tokens |
| Shared sessions | SHA-256 session-token hashes in PostgreSQL; supports multiple app Pods |
| Admin portal | Create, list, update and delete users |
| Roles | ADMIN / USER; authorization checked on every request |
| Account state | ACTIVE / INACTIVE; inactive users cannot sign in |
| Dashboard | Total, active, inactive users; serving Pod hostname |
| Account settings | Profile display, password change and session revocation |
| User directory | Client-side search, role/status filters, CSV export |
| Security | Prepared statements, input validation, CSRF tokens, HttpOnly SameSite cookies, non-root container |
| Operations | Liveness/startup/readiness probes, HPA/PDB examples, app logging |
| Persistence | PostgreSQL PVC; Flyway versioned database migrations |

## 2. Three-tier architecture

```text
                Browser / UI (HTML, JSP, CSS, JS)
                              |
                  localhost:8080 over SSH tunnel
                              |
                    [Optional Ingress/Gateway]
                              |
                     nexora-service :80
                       /             \
                 Java Pod 1         Java Pod 2
                 Tomcat :8080       Tomcat :8080
                       \             /
                        \           /
                   postgres-service :5432
                             |
                       PostgreSQL 17
                             |
                       postgres-pvc (2Gi)
```

Java internal request path: **HTTP request → CSRF Filter → Authentication Filter → Servlet Controller → Service (business logic) → DAO (prepared JDBC) → HikariCP → PostgreSQL**. Shared database sessions mean load balancing requires no sticky sessions.

### Containers and infrastructure

- **Docker Compose test:** PostgreSQL container, one-shot Flyway/administrator migration container, one web container. HTTP port **8080 is bound to loopback only**.
- **KIND/Kubernetes test:** Namespace `production`, **2** app Pods, **1** PostgreSQL Pod, 2Gi PVC, stable ClusterIP Services, one-shot migration Job.
- **Optional only:** Ingress, Metrics Server/HPA, NetworkPolicy (requires enforcing CNI), Prometheus Operator rules. Do **not** apply these without verifying prerequisites.
- **Image:** `nexora-app:1.0.0`; multi-stage Maven → Tomcat, non-root UID 10001.
- **Database:** `userdb`; application connects as restricted `nexora_user`. Database admin is used only by migrations/initialization.

## 3. Repository layout

```text
.
├── pom.xml                       # Maven Java 21 WAR and tests
├── Dockerfile                    # Multi-stage build, non-root Tomcat
├── compose.yaml                  # Fast local Docker end-to-end demo
├── .env.example                  # Credential template (copy to .env)
├── Jenkinsfile                   # Build, test and image verification
├── .github/workflows/ci.yml      # GitHub Actions checks
├── database/init.sql             # First-time PostgreSQL role creation
├── src/
│   ├── main/java/com/nexora/
│   │   ├── config/               # HikariCP, Flyway bootstrap, lifecycle
│   │   ├── controller/           # Auth and user CRUD/settings Servlets
│   │   ├── service/              # Business logic, database sessions
│   │   ├── dao/                  # JDBC prepared SQL statements
│   │   ├── model/                # User model
│   │   ├── filter/               # Authentication and CSRF
│   │   ├── util/                 # Validation and BCrypt
│   │   └── health/               # Health endpoints
│   ├── main/resources/           # Logback and Flyway SQL
│   ├── main/webapp/              # JSP views, CSS and JavaScript
│   └── test/java/                # Unit and opt-in DB integration tests
├── kubernetes/                   # Namespace, Secrets template, PVC, Deployments,
│                                # Services, migration Job, policies, scaling
├── scripts/                      # Build/load, deploy, verify, HTTP smoke test
├── monitoring/                   # PrometheusRule alerts
└── docs/                         # Architecture, deployment, troubleshooting
```

## 4. Prerequisites

**For the quick Docker Compose path (recommended first):**

- Linux host, Docker Engine **with Compose v2 plugin** (`docker compose version`).
- Git; internet access to Docker Hub and Maven Central.
- Recommended for an isolated demo: at least **2 vCPUs**, **4 GiB RAM**, and **10 GiB free disk**. More capacity may be needed with an existing busy KIND cluster. Your EC2 host must already be running; EC2 charges may apply.
- No host Java, Maven or PostgreSQL installation is needed: the image builder compiles the WAR.

**For Kubernetes:**

- Docker, `kind`, `kubectl`, an operational KIND cluster and a **working default StorageClass**.
- Existing cluster context may be `kind-pruthviraj-kind-cluster`. Set `KIND_CLUSTER` and `EXPECTED_CONTEXT` explicitly if different.
- Optional extensions need their own controllers/operators, metrics APIs, and capacity.

Official installation guides:
- [Install Docker Engine on Ubuntu](https://docs.docker.com/engine/install/ubuntu/)
- [Install Docker Compose plugin](https://docs.docker.com/compose/install/linux/)
- [Install KIND](https://kind.sigs.k8s.io/docs/user/quick-start/)
- [Install kubectl](https://kubernetes.io/docs/tasks/tools/install-kubectl-linux/)

## 5. Quick start — Docker Compose (first end-to-end test)

**A. Clone the completed branch** (until the PR is merged into `main`):

```bash
git clone -b feature/nexora-complete-lab https://github.com/Pruthviraj7733/user-managment-site.git
cd user-managment-site
```

If already cloned, do not overwrite uncommitted files. Back them up or use a **separate directory** for this branch.

**B. Set local-only credentials:**

```bash
umask 077
cp .env.example .env
chmod 600 .env
vi .env
```

Set unique strong values for `POSTGRES_PASSWORD`, `DB_PASSWORD` and `ADMIN_PASSWORD` (at least 12 characters for the admin login), plus your `ADMIN_EMAIL`. The two DB passwords **must be different**. Do not use spaces around `=`. Never commit `.env`.

**C. Build and start the database, migration and web containers:**

```bash
docker compose config --quiet
docker compose up -d --build
docker compose ps -a
```

The one-shot `migrate` service should finish **Exited (0)**. The `db` and `web` services should be running/healthy. First startup may require pulling images and dependencies.

**D. Check health and logs:**

```bash
docker compose logs --tail=80 migrate
docker compose logs --tail=80 web
curl -fsS http://127.0.0.1:8080/health/live
curl -fsS http://127.0.0.1:8080/health/ready
curl -fsS http://127.0.0.1:8080/login | grep 'Welcome back'
```

Expected: `UP`, `READY`, and an HTML login page. These are intended results, not a claim that the checks have already passed on your machine.

**E. Browser access:**

- On the Docker host: [http://localhost:8080](http://localhost:8080)
- If Docker runs on an EC2 instance, use **SSH local forwarding** from your laptop:

```bash
ssh -i YOUR_KEY.pem -L 8080:127.0.0.1:8080 ubuntu@EC2_PUBLIC_IP
```

Then open `http://localhost:8080` on the laptop. Keep the SSH session open. **Do not** expose port 8080 publicly, especially with `COOKIE_SECURE=false`.

Sign in with `ADMIN_EMAIL` / `ADMIN_PASSWORD` from your local `.env`. Test creating, editing, deactivating and deleting a sample user; then sign in as a standard user and verify admin routes are forbidden.

**Stop the demo (preserves data):** `docker compose down`.

**Delete demo database data (DESTRUCTIVE):** `docker compose down -v`. Do this only for disposable lab data.

**IMPORTANT:** `database/init.sql` runs **only when PostgreSQL initializes a fresh volume**. Changing `.env` DB passwords later does not change existing database credentials. Do not delete a real data volume to “fix” a password.

## 6. Kubernetes / KIND deployment

Start only after the Docker Compose test passes.

**A. Inspect your cluster and avoid collisions in the shared `production` namespace:**

```bash
kubectl config current-context
kubectl get nodes -o wide
kubectl get storageclass
kubectl get deploy,pods,svc,pvc -n production
docker info
df -h /
free -h
```

The manifests use resource names `postgres`, `postgres-pvc`, `postgres-service`, `nexora-app`, `nexora-service`, etc. The deployment script **refuses to overwrite an unrelated existing PostgreSQL Deployment**. Check other possible resource-name conflicts manually. KIND's default network provider may not enforce NetworkPolicies.

**B. Build and load the image into KIND** (this runs the Maven unit tests):

```bash
bash scripts/build.sh
```

Override cluster name if needed: `KIND_CLUSTER=mycluster bash scripts/build.sh`.

**C. Prepare the Kubernetes Secret:**

```bash
umask 077
cp kubernetes/secret.example.yaml kubernetes/secret.yaml
chmod 600 kubernetes/secret.yaml
vi kubernetes/secret.yaml
git check-ignore kubernetes/secret.yaml
```

Replace all `REPLACE_WITH_...` values. **Do not put real passwords in `secret.example.yaml` or Git history**. For public production systems use a secrets manager and encrypted storage; basic Kubernetes Secret objects are not an external secrets vault.

**D. Deploy in dependency order:**

```bash
bash scripts/deploy.sh
bash scripts/verify.sh
```

This runs: Namespace → ConfigMap/Secret/init SQL ConfigMap → PVC → PostgreSQL → Flyway migration and administrator setup → restricted app role → Java Deployment (two Pods) → PDB → status verification. Existing PVC data is preserved.

**E. Use Kubernetes port-forward:**

```bash
kubectl port-forward --address 127.0.0.1 -n production svc/nexora-service 8080:80
```

Test in another terminal: `curl -fsS http://127.0.0.1:8080/health/ready`. Use the same SSH tunnel as above if KIND is on a remote EC2 host. Stop any Docker Compose web service first if it already occupies host port 8080.

**F. Useful operations:**

```bash
kubectl get pods -n production -o wide
kubectl get svc,ep,pvc -n production
kubectl logs -n production deploy/nexora-app --tail=100
kubectl logs -n production job/nexora-migration
kubectl rollout status -n production deployment/nexora-app
kubectl rollout history -n production deployment/nexora-app
```

## 7. Testing checklist

- [ ] Maven `clean verify` succeeds and unit tests pass.
- [ ] Docker image builds and runs as UID **10001**.
- [ ] PostgreSQL initializes a fresh volume; migration Job exits zero.
- [ ] `/health/live` returns 200 `UP`; `/health/ready` returns 200 `READY`.
- [ ] Initial admin can log in; invalid password is rejected.
- [ ] Admin can create, edit, disable and delete a sample account.
- [ ] Deactivated account cannot log in or use old sessions.
- [ ] Standard USER receives HTTP 403 on `/users`.
- [ ] CSRF-protected POST without a token returns HTTP 403.
- [ ] Changing password invalidates active sessions.
- [ ] Both Kubernetes Java Pods are ready and answer health requests.
- [ ] Data survives Java Pod recreation and PostgreSQL Pod recreation with retained PVC.
- [ ] A user can remain logged in when traffic switches between Java Pods (shared DB sessions).
- [ ] Rolling update and rollback succeed.

**Database integration tests** are guarded by `RUN_DB_TESTS=true` **and** require `DB_NAME=userdb_test`. They must not run against the production database.

## 8. Monitoring, CI/CD and security

- **Jenkins:** `Jenkinsfile` checks out, builds/tests WAR, archives artifact, builds Docker image and verifies non-root UID; registry push and cluster deployment are deliberately excluded until registry/IAM credentials and approvals are configured.
- **GitHub Actions:** `.github/workflows/ci.yml` validates Maven and Docker builds for pull requests/pushes when Actions is enabled.
- **Prometheus:** `monitoring/prometheus-rules.yaml` requires Prometheus Operator/CRD and kube-state-metrics. Application request metrics require further instrumentation.
- **HPA:** optional; requires Metrics Server. **PDB:** protects eligible voluntary evictions, not node crashes.
- **NetworkPolicy:** optional; only effective when the CNI enforces it. Confirm DNS and traffic before enabling.
- **TLS:** not configured by default; local HTTP on 127.0.0.1 is for learning. Set `COOKIE_SECURE=true` and terminate HTTPS before internet exposure.

## 9. Limitations before real production

This lab deliberately uses **one PostgreSQL instance**, with no high-availability standby, backup automation or restore validation. It also lacks login rate limiting, comprehensive audit trails, full transactional administrator invariants, container image signing, secret rotation, penetration testing and load testing. Do not treat the label `production` as proof of production readiness.

For more detail see [Architecture](docs/architecture.md), [Deployment Guide](docs/deployment.md) and [Troubleshooting](docs/troubleshooting.md).
