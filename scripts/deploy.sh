#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
NAMESPACE=production
EXPECTED_CONTEXT="${EXPECTED_CONTEXT:-kind-pruthviraj-kind-cluster}"
CURRENT_CONTEXT="$(kubectl config current-context)"
if [[ "$CURRENT_CONTEXT" != "$EXPECTED_CONTEXT" ]]; then
  echo "Wrong cluster context: $CURRENT_CONTEXT (expected $EXPECTED_CONTEXT)" >&2; exit 1
fi
kubectl cluster-info >/dev/null
if [[ ! -f kubernetes/secret.yaml ]]; then
  echo "Create kubernetes/secret.yaml from kubernetes/secret.example.yaml first." >&2; exit 1
fi
if grep -q "REPLACE_WITH_" kubernetes/secret.yaml; then
  echo "Replace placeholder secrets before deploying." >&2; exit 1
fi
if kubectl get deploy postgres -n "$NAMESPACE" -o json 2>/dev/null | grep -q '"app.kubernetes.io/part-of": "nexora"'; then
  echo "Existing Nexora PostgreSQL deployment found; keeping PVC intact."
elif kubectl get deploy postgres -n "$NAMESPACE" >/dev/null 2>&1; then
  echo "Refusing to overwrite an unrelated PostgreSQL deployment in production." >&2; exit 1
fi
echo "[1/9] Namespace, ConfigMap, Secret and ServiceAccount"
kubectl apply -f kubernetes/namespace.yaml
kubectl apply -f kubernetes/configmap.yaml
kubectl apply -f kubernetes/secret.yaml
kubectl apply -f kubernetes/service-account.yaml
kubectl create configmap postgres-init -n "$NAMESPACE" --from-file=init.sql=database/init.sql --dry-run=client -o yaml | kubectl apply -f -
echo "[2/9] Persistent data storage"
kubectl apply -f kubernetes/postgres-pvc.yaml
echo "[3/9] PostgreSQL Service and single-replica database"
kubectl apply -f kubernetes/postgres-service.yaml
kubectl apply -f kubernetes/postgres-deployment.yaml
echo "[4/9] Waiting for PostgreSQL readiness"
kubectl rollout status deploy/postgres -n "$NAMESPACE" --timeout=300s
echo "[5/9] Schema migrations and administrator bootstrap"
kubectl delete job nexora-migration -n "$NAMESPACE" --ignore-not-found --wait=true
kubectl apply -f kubernetes/migration-job.yaml
if ! kubectl wait -n "$NAMESPACE" --for=condition=complete job/nexora-migration --timeout=630s; then
  kubectl logs -n "$NAMESPACE" job/nexora-migration || true
  echo "Database migration failed; application not deployed." >&2; exit 1
fi
kubectl logs -n "$NAMESPACE" job/nexora-migration
echo "[6/9] Restrict Flyway history access"
kubectl exec -n "$NAMESPACE" deploy/postgres -- sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "REVOKE ALL ON TABLE public.flyway_schema_history FROM nexora_user;"'
echo "[7/9] Application Service and 2 replicas"
kubectl apply -f kubernetes/java-service.yaml
kubectl apply -f kubernetes/java-deployment.yaml
kubectl rollout status deploy/nexora-app -n "$NAMESPACE" --timeout=600s
echo "[8/9] PodDisruptionBudget"
kubectl apply -f kubernetes/java-pdb.yaml
echo "[9/9] Status"
kubectl get deployments,pods,services,pvc,jobs -n "$NAMESPACE" -o wide
echo "Nexora deployment submitted; verify using ./scripts/verify.sh."
echo "Ingress, HPA, NetworkPolicy and Prometheus rules remain OPTIONAL."
