# Nexora — Troubleshooting and RCA Guide

## Investigation workflow

**Symptom → blast radius → recent changes → observe Pods/Services/endpoints → inspect logs/events → isolate layer → fix → verify → document RCA and prevention.**

### Quick triage

```bash
docker compose ps -a
docker compose logs --tail=100 db migrate web
docker image inspect nexora-app:1.0.0
kubectl config current-context
kubectl get pods,deploy,svc,pvc -n production -o wide
kubectl get events -n production --sort-by=.lastTimestamp
kubectl get endpointslices -n production
```

## Docker build fails

- `unzip: not found` / exit **127**: Docker runtime image is missing `unzip`. Verify `apt-get install ... unzip` in the Tomcat stage; rebuild.
- `COPY --from=builder ... nexora.war` fails: verify Maven `finalName=nexora`, Java compilation and tests.
- Maven dependency resolution: check DNS, Maven Central access and exact dependency versions.
- Disk/memory: `df -h /`, `free -h`, `docker system df`; avoid indiscriminate volume deletion.

```bash
docker build --progress=plain -t nexora-app:1.0.0 .
```

## Docker Compose migration fails

```bash
docker compose ps -a
docker compose logs db
docker compose logs migrate
```

Check that `.env` has all four strong values; init SQL runs only on fresh PostgreSQL storage. A previous database volume may already contain a role with an older password; updating `.env` alone does not update it. **Do not wipe a valuable volume**.

Check schema grants and whether `nexora_user` can access `users` and `login_sessions`. Flyway checksum mismatches mean a previously applied SQL migration changed; add a new versioned migration rather than editing history.

## Pod Pending

```bash
kubectl describe pod POD_NAME -n production
kubectl get nodes -o wide
kubectl get storageclass
kubectl describe pvc postgres-pvc -n production
kubectl describe nodes
```

Look for insufficient CPU/memory, missing default StorageClass, volume binding, taints and node pressure.

## ImagePullBackOff

```bash
docker images nexora-app
kind load docker-image nexora-app:1.0.0 --name pruthviraj-kind-cluster
kubectl describe pod POD_NAME -n production
```

KIND nodes have their own containerd image stores; a host Docker image is not automatically present inside them.

## CrashLoopBackOff and failed probes

```bash
kubectl describe pod POD_NAME -n production
kubectl logs POD_NAME -n production --previous
kubectl logs POD_NAME -n production
kubectl top pods -n production
```

Check JDBC settings, credentials, migration completion, health probe paths, OOMKilled, permissions, Tomcat logs and PostgreSQL status. `/health/live` checks Tomcat process; `/health/ready` checks database query, so a database outage should affect readiness without causing aggressive restarts.

## PostgreSQL DNS and network

```bash
kubectl get svc postgres-service -n production
kubectl get endpointslices -n production -l kubernetes.io/service-name=postgres-service
kubectl exec -n production POD_NAME -- getent hosts postgres-service
kubectl exec -n production POD_NAME -- curl --max-time 5 -v telnet://postgres-service:5432
kubectl logs -n production deploy/postgres --tail=100
```

A TCP connection does **not** prove successful PostgreSQL authentication or correct grants. Compare ConfigMap/Secret key names against the application and migration Job manifests (without printing credential values).

## App login and HTTP errors

- 401: incorrect email/password or inactive account.
- 403: user role authorization or invalid/missing CSRF token.
- 404: path not mapped or missing user.
- 500: Java exception, database error, or unavailable migration schema.
- 503: readiness health reports unavailable DB.
- Cookie blocked on HTTP: `COOKIE_SECURE=true` requires HTTPS. **Only** set false for private HTTP/loopback lab.
- Session unexpectedly invalid: verify `login_sessions` rows, expiry, disabled user and cross-Pod shared database.

Use the browser developer Network tab and Tomcat logs; never paste passwords/session cookies into issue trackers.

## NetworkPolicy

```bash
kubectl get networkpolicy -n production
kubectl get pods --show-labels -n production
kubectl get pods -n kube-system --show-labels
```

NetworkPolicies are declarative; they do nothing on a CNI without policy enforcement. They can block required DNS, DB or app-to-app health checks if selectors/ports are wrong.

## Rollout and rollback

```bash
kubectl rollout status deploy/nexora-app -n production
kubectl rollout history deploy/nexora-app -n production
kubectl get replicasets -n production
kubectl rollout undo deploy/nexora-app -n production
```

Roll back only compatible application releases; Flyway schema is not automatically rolled back.

## Incident report template

- **Title / date / duration:**
- **Severity and business impact:**
- **User-visible symptoms:**
- **First observed metrics / logs:**
- **Recent changes:**
- **Timeline of investigation:**
- **Confirmed root cause:**
- **Mitigation and permanent fix:**
- **Recovery verification / evidence:**
- **Preventive actions / owner / follow-up:**
