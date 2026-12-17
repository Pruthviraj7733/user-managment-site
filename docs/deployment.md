# Nexora — Reproducible Deployment Runbook

This guide assumes an **isolated practice environment**. Review all commands before running. NEVER delete an existing production namespace or database PVC casually.

## A. Preparation

Prerequisites: Git, Docker Engine and Docker Compose v2. For Kubernetes additionally install kind and kubectl and ensure a working default StorageClass. See [installation instructions](../README.md).

```bash
git clone -b main https://github.com/Pruthviraj7733/user-managment-site.git
cd user-managment-site
docker version
docker compose version
df -h /
free -h
```

If your original checkout contains unpushed local work, use a separate directory instead of forcibly switching or resetting branches.

## B. Fast Docker-only end-to-end test

```bash
chmod a+r database/init.sql
umask 077
cp .env.example .env
chmod 600 .env
vi .env
```

Edit: `POSTGRES_PASSWORD`, `DB_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`. Use different strong DB passwords. Avoid whitespace around equals signs.

```bash
docker compose config --quiet
docker compose up -d --build --wait
docker compose ps -a
docker compose logs --tail=80 migrate
docker compose logs --tail=80 web
curl -fsS http://127.0.0.1:8080/health/live
curl -fsS http://127.0.0.1:8080/health/ready
```

Expect the migration service to complete with exit code **0**. PostgreSQL and web should be running and ready. Use browser `http://localhost:8080` from the host. For remote EC2, run on your laptop:

```bash
ssh -i YOUR_KEY.pem -L 8080:127.0.0.1:8080 ubuntu@EC2_PUBLIC_IP
```

Then browse `http://localhost:8080`. On your host, `docker compose down` stops services but retains data. `docker compose down -v` **deletes lab database volume and all its data**.

## C. KIND deployment

Run these first:

```bash
kubectl config current-context
kubectl get nodes -o wide
kubectl get storageclass
kubectl get deploy,pods,svc,pvc -n production
kind get clusters
```

If creating a new disposable KIND cluster (only if none exists):

```bash
kind create cluster --name pruthviraj-kind-cluster
kubectl config use-context kind-pruthviraj-kind-cluster
```

Check enough RAM/CPU/disk and any existing workloads before running. Default single-node KIND can run two replicas on one host but does not provide node-level HA.

### Build and load the image

```bash
bash scripts/build.sh
```

This builds `nexora-app:2.0.0` with embedded Maven tests and loads the image into the cluster's node container image stores.

### Create local Kubernetes Secret

```bash
umask 077
cp kubernetes/secret.example.yaml kubernetes/secret.yaml
chmod 600 kubernetes/secret.yaml
vi kubernetes/secret.yaml
git check-ignore kubernetes/secret.yaml
```

Ensure there are no placeholders. Never commit real credentials. Note: when reusing a PostgreSQL PVC, changing Secret values will **not** reset PostgreSQL role passwords created at initial bootstrap.

### Deploy dependencies then the Java service

```bash
bash scripts/deploy.sh
bash scripts/verify.sh
```

The script checks the active context and obvious PostgreSQL Deployment collision. It applies the namespace, ConfigMap, Secret, ServiceAccount, PostgreSQL initialization ConfigMap and PVC, waits for PostgreSQL, runs the one-shot migration Job and creates the first administrator if missing, revokes app access to Flyway history, then deploys two Java Pods and Service/PDB.

**Troubleshooting if migration fails:**

```bash
kubectl get pods,jobs -n production
kubectl logs -n production job/nexora-migration
kubectl logs -n production deploy/postgres
kubectl describe pod -n production -l app=nexora-migration
```

### Access through port-forward

```bash
kubectl port-forward --address 127.0.0.1 svc/nexora-service 8080:80 -n production
```

From the host or SSH-tunneled laptop, open `http://localhost:8080`. Do not run Docker Compose on 8080 simultaneously.

### Manual test matrix

1. Login with initial administrator; wrong password must fail.
2. Create an employee, HR manager and another administrator, edit their details, set INACTIVE, verify authentication denied.
3. Test standard-user request to `/users` is forbidden.
4. Submit a POST without valid CSRF token; verify 403.
5. Check both Java Pods and failover by deleting one Pod (Deployment recreates it).
6. Restart PostgreSQL Pod with PVC retained, verify database contents persist.
7. Update to a distinct image tag and verify RollingUpdate / rollback.

## D. Optional advanced lab resources

- Metrics Server: `kubectl top nodes` should work before `kubectl apply -f kubernetes/java-hpa.yaml`.
- PDB is already applied by deployment script.
- NetworkPolicy: apply **only if your CNI enforces it** and you have verified allowed DNS, app and PostgreSQL traffic.
- Ingress: requires a maintained controller, hostname/DNS and TLS for external use. Private port-forward requires no Ingress.
- PrometheusRules: require Prometheus Operator CRD, kube-state-metrics and matching selector.

## E. Monitoring and rollback

```bash
kubectl get deploy,pods,svc,pvc -n production -o wide
kubectl logs -n production deploy/nexora-app --tail=100
kubectl logs -n production deploy/postgres --tail=100
kubectl rollout status -n production deploy/nexora-app
kubectl rollout history -n production deploy/nexora-app
kubectl rollout undo -n production deploy/nexora-app
```

Database migrations are not undone by a Deployment rollback. Plan expand/contract schema changes and compatible releases.

## F. Non-destructive cleanup

```bash
kubectl delete -f kubernetes/java-deployment.yaml --ignore-not-found
kubectl delete -f kubernetes/java-service.yaml --ignore-not-found
kubectl delete -f kubernetes/java-pdb.yaml --ignore-not-found
kubectl delete -f kubernetes/postgres-deployment.yaml --ignore-not-found
kubectl delete -f kubernetes/postgres-service.yaml --ignore-not-found
```

This leaves `postgres-pvc` intact. **Do not** delete the PVC, namespace or KIND cluster if it contains unrelated or valuable data. Deleting cluster/volumes is destructive. Use backups first.
