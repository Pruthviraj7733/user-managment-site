#!/usr/bin/env bash
# End-to-end HTTP smoke test. Intended ONLY for disposable lab deployments.
set -euo pipefail
BASE_URL="${BASE_URL:-http://127.0.0.1:8080}"
ADMIN_EMAIL="${ADMIN_EMAIL:-admin@example.com}"
: "${ADMIN_PASSWORD:?Set ADMIN_PASSWORD in the environment}"
USER_EMAIL="nexora-test-$(date +%s)-$RANDOM@example.com"
USER_PASSWORD="TemporaryPassword123!"
ADMIN_COOKIES="$(mktemp)"
USER_COOKIES="$(mktemp)"
trap 'rm -f "$ADMIN_COOKIES" "$USER_COOKIES"' EXIT

function csrf_from_page() {
  grep -oE 'name="csrf" value="[^"]+"' | head -1 | cut -d '"' -f4
}
echo "[1] Verify health and login page"
[[ "$(curl -fsS "$BASE_URL/health/live")" == UP ]]
[[ "$(curl -fsS "$BASE_URL/health/ready")" == READY ]]
LOGIN_HTML="$(curl -fsS -c "$ADMIN_COOKIES" "$BASE_URL/login")"
ADMIN_CSRF="$(printf '%s' "$LOGIN_HTML" | csrf_from_page)"
[[ -n "$ADMIN_CSRF" ]] || { echo "Login CSRF token missing" >&2; exit 1; }

echo "[2] Verify invalid login is rejected"
BAD_CODE="$(curl -sS -o /dev/null -w '%{http_code}' -b "$ADMIN_COOKIES" -c "$ADMIN_COOKIES" \
    --data-urlencode "csrf=$ADMIN_CSRF" --data-urlencode "email=$ADMIN_EMAIL" \
    --data-urlencode 'password=incorrect-password' "$BASE_URL/login")"
[[ "$BAD_CODE" == 401 ]] || { echo "Expected login 401, received $BAD_CODE" >&2; exit 1; }

echo "[3] Verify administrator login and dashboard"
LOGIN_CODE="$(curl -sS -o /dev/null -w '%{http_code}' -b "$ADMIN_COOKIES" -c "$ADMIN_COOKIES" \
    --data-urlencode "csrf=$ADMIN_CSRF" --data-urlencode "email=$ADMIN_EMAIL" \
    --data-urlencode "password=$ADMIN_PASSWORD" "$BASE_URL/login")"
[[ "$LOGIN_CODE" == 302 ]] || { echo "Expected admin login redirect 302, received $LOGIN_CODE" >&2; exit 1; }
curl -fsS -b "$ADMIN_COOKIES" "$BASE_URL/dashboard" | grep -q "Runtime information"
USERS_HTML="$(curl -fsS -b "$ADMIN_COOKIES" "$BASE_URL/users")"
printf '%s' "$USERS_HTML" | grep -q "Team members"
ADMIN_CSRF="$(printf '%s' "$USERS_HTML" | csrf_from_page)"

echo "[4] Verify missing CSRF is rejected"
NO_CSRF_CODE="$(curl -sS -o /dev/null -w '%{http_code}' -b "$ADMIN_COOKIES" -c "$ADMIN_COOKIES" \
    --data-urlencode "name=Rejected User" --data-urlencode "email=reject@example.com" \
    --data-urlencode "password=$USER_PASSWORD" --data-urlencode "role=USER" --data-urlencode "status=ACTIVE" \
    "$BASE_URL/users/create")"
[[ "$NO_CSRF_CODE" == 403 ]] || { echo "Expected CSRF 403, received $NO_CSRF_CODE" >&2; exit 1; }

echo "[5] Create standard user as administrator"
CREATE_CODE="$(curl -sS -o /dev/null -w '%{http_code}' -b "$ADMIN_COOKIES" -c "$ADMIN_COOKIES" \
    --data-urlencode "csrf=$ADMIN_CSRF" --data-urlencode "name=Automation Test User" \
    --data-urlencode "email=$USER_EMAIL" --data-urlencode "password=$USER_PASSWORD" \
    --data-urlencode "role=USER" --data-urlencode "status=ACTIVE" "$BASE_URL/users/create")"
[[ "$CREATE_CODE" == 302 ]] || { echo "Expected create 302, received $CREATE_CODE" >&2; exit 1; }
curl -fsS -b "$ADMIN_COOKIES" "$BASE_URL/users" | grep -q "$USER_EMAIL"

echo "[6] Standard user can log in but cannot view admin routes"
USER_CSRF="$(curl -fsS -c "$USER_COOKIES" "$BASE_URL/login" | csrf_from_page)"
USER_LOGIN="$(curl -sS -o /dev/null -w '%{http_code}' -b "$USER_COOKIES" -c "$USER_COOKIES" \
    --data-urlencode "csrf=$USER_CSRF" --data-urlencode "email=$USER_EMAIL" \
    --data-urlencode "password=$USER_PASSWORD" "$BASE_URL/login")"
[[ "$USER_LOGIN" == 302 ]] || { echo "Standard user login failed: $USER_LOGIN" >&2; exit 1; }
USER_DASH="$(curl -sS -o /dev/null -w '%{http_code}' -b "$USER_COOKIES" "$BASE_URL/dashboard")"
[[ "$USER_DASH" == 200 ]] || { echo "Standard user dashboard failed: $USER_DASH" >&2; exit 1; }
USER_ADMIN="$(curl -sS -o /dev/null -w '%{http_code}' -b "$USER_COOKIES" "$BASE_URL/users")"
[[ "$USER_ADMIN" == 403 ]] || { echo "Expected admin route 403, received $USER_ADMIN" >&2; exit 1; }

echo "[7] Delete disposable test account"
USERS_HTML="$(curl -fsS -b "$ADMIN_COOKIES" "$BASE_URL/users")"
ADMIN_CSRF="$(printf '%s' "$USERS_HTML" | csrf_from_page)"
# Find the row holding the unique email and extract the edit link's numeric id.
USER_ID="$(printf '%s' "$USERS_HTML" | awk -v email="$USER_EMAIL" '
  BEGIN { RS="</tr>" }
  index($0,email) {
    if (match($0, /users\/edit\?id=[0-9]+/)) {
      link=substr($0,RSTART,RLENGTH)
      sub(/^.*=/,"",link)
      print link
      exit
    }
  }
')"
[[ -n "$USER_ID" ]] || { echo "Created user ID missing from directory" >&2; exit 1; }
DELETE_CODE="$(curl -sS -o /dev/null -w '%{http_code}' -b "$ADMIN_COOKIES" -c "$ADMIN_COOKIES" \
    --data-urlencode "csrf=$ADMIN_CSRF" --data-urlencode "id=$USER_ID" "$BASE_URL/users/delete")"
[[ "$DELETE_CODE" == 302 ]] || { echo "Expected delete redirect 302, received $DELETE_CODE" >&2; exit 1; }
if curl -fsS -b "$ADMIN_COOKIES" "$BASE_URL/users" | grep -q "$USER_EMAIL"; then
    echo "Deleted user still present" >&2; exit 1
fi
echo "PASS: health, login, dashboard, CSRF, create, role authorization and delete."
