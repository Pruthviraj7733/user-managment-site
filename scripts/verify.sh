#!/usr/bin/env bash
set -euo pipefail
NAMESPACE=production
EXPECTED_CONTEXT="${EXPECTED_CONTEXT:-kind-pruthviraj-kind-cluster}"
if [[ "$(kubectl config current-context)" != "$EXPECTED_CONTEXT" ]]; then
  echo "Unexpected kubectl context." >&2; exit 1
fi
kubectl rollout status deployment/postgres -n "$NAMESPACE" --timeout=120s
kubectl rollout status deployment/nexora-app -n "$NAMESPACE" --timeout=120s
kubectl get deployments,pods,services,pvc -n "$NAMESPACE" -o wide
PVC_STATUS="$(kubectl get pvc postgres-pvc -n "$NAMESPACE" -o jsonpath='{.status.phase}')"
[[ "$PVC_STATUS" == "Bound" ]] || { echo "PVC not Bound: $PVC_STATUS" >&2; exit 1; }
kubectl exec -n "$NAMESPACE" deploy/postgres -- sh -c 'pg_isready -h 127.0.0.1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
PODS="$(kubectl get pods -n "$NAMESPACE" -l app=nexora --field-selector=status.phase=Running -o jsonpath='{.items[*].metadata.name}')"
POD_COUNT="$(wc -w <<< "$PODS")"
[[ "$POD_COUNT" -ge 2 ]] || { echo "Expected two running application Pods, found $POD_COUNT" >&2; exit 1; }
for POD in $PODS; do
  echo "Checking Pod $POD"
  kubectl exec "$POD" -n "$NAMESPACE" -- getent hosts postgres-service
  kubectl exec "$POD" -n "$NAMESPACE" -- curl -fsS --max-time 10 http://127.0.0.1:8080/health/live
  kubectl exec "$POD" -n "$NAMESPACE" -- curl -fsS --max-time 10 http://127.0.0.1:8080/health/ready
done
FIRST_POD="$(awk '{print $1}' <<< "$PODS")"
kubectl exec "$FIRST_POD" -n "$NAMESPACE" -- curl -fsS --max-time 10 http://nexora-service/health/live
kubectl get endpointslices -n "$NAMESPACE" -l kubernetes.io/service-name=nexora-service
kubectl get endpointslices -n "$NAMESPACE" -l kubernetes.io/service-name=postgres-service
echo "Automated health and networking verification passed."
echo "Browser login/CRUD, persistence, rollback and cross-Pod session tests remain manual."
