"""Run only against a disposable Nexora HRMS environment."""
import datetime as dt
import http.cookiejar
import os
import re
import secrets
import urllib.error
import urllib.parse
import urllib.request

BASE = os.environ.get("BASE_URL", "http://127.0.0.1:8080")
suffix = secrets.token_hex(5)
password = secrets.token_urlsafe(20)
hr_email = f"hr-{suffix}@example.com"
employee_email = f"employee-{suffix}@example.com"


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


class Client:
    def __init__(self):
        self.jar = http.cookiejar.CookieJar()
        self.http = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar), NoRedirect)

    def request(self, path, expected=200, **fields):
        data = None
        if fields:
            fields["csrf"] = next(c.value for c in self.jar if c.name == "NEXORA_CSRF")
            data = urllib.parse.urlencode(fields).encode()
        try:
            response = self.http.open(BASE + path, data, timeout=45)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            body = response.read().decode()
            if response.code == 200 and response.headers.get_content_type() == "text/html":
                assert body.strip().endswith("</html>"), path
            assert response.code == expected, (path, response.code, expected, body[-400:])
            return body

    def login(self, email, secret=password, expected=302):
        self.request("/login")
        self.request("/login", expected, email=email, password=secret)


def record_id(page, text, pattern):
    for row in page.split("</tr>"):
        if text in row:
            return re.search(pattern, row)[1]
    raise AssertionError(f"Missing {text}")


admin, hr, employee = Client(), Client(), Client()
admin.login(os.environ.get("ADMIN_EMAIL", "admin@example.com"), os.environ["ADMIN_PASSWORD"])
for path in ["dashboard", "users/create", "organization", "permissions", "activity", "audit", "settings", "attendance"]:
    admin.request("/" + path)
admin.request("/users/create", 302, role="HR", name="HR Tester", status="ACTIVE", email=hr_email, password=password)
hr_id = record_id(admin.request("/users"), hr_email, r"edit\?id=(\d+)")
hr.login(hr_email)
for path in ["dashboard", "employees/create", "attendance", "leave", "reports", "settings", "activity"]:
    hr.request("/" + path)
hr.request("/audit", 403)
hr.request("/users", 403)
hr.request("/employees/edit?id=" + hr_id, 403)
hr.request("/employees/edit", 403, id=hr_id, name="Forbidden Test", email=hr_email, role="EMPLOYEE", status="ACTIVE")
hr.request("/employees/create", 403, role="ADMIN")
for kind in ["departments", "designations"]:
    hr.request("/organization", 302, kind=kind, name=kind + suffix)
form = hr.request("/employees/create")
department, designation = [re.search(r'value="(\d+)"[^>]*>' + k + suffix, form)[1]
                           for k in ("departments", "designations")]
person = dict(name="Employee Tester", email=employee_email, role="EMPLOYEE", status="ACTIVE",
              manager=hr_id, department=department, designation=designation, joined="2024-01-01")
hr.request("/employees/create", 302, password=password, **person)
uid = record_id(hr.request("/employees"), employee_email, r"edit\?id=(\d+)")
hr.request("/employees/edit?id=" + uid)
employee.login(employee_email)
assert "HR Tester" in employee.request("/dashboard")
assert "departments" + suffix in employee.request("/settings")
employee.request("/settings/profile", 302, phone="5551234", address="New address", role="ADMIN", id=hr_id)
assert "5551234" in employee.request("/settings")
for path in ["users", "employees", "reports?type=leave", "audit", "organization", "permissions"]:
    employee.request("/" + path, 403)
employee.request("/permissions", 403, permission="apply")
employee.request("/attendance", 302, action="in", employee=hr_id)
employee.request("/attendance", 400, action="in")
employee.request("/attendance", 302, action="out")
employee.request("/attendance", 400, action="out")
hr.request("/attendance", 302, employee=uid, start="2024-03-01T09:00", end="2024-03-01T17:30")
assert "8.50" in employee.request("/attendance")
assert "8.50" in admin.request("/attendance")
admin.request("/attendance", 403, action="in")
hr.request("/leave", 302, employee=uid, action="balance", days=5)
today = dt.datetime.now(dt.timezone.utc).date()
for offset, action in [(2, "APPROVED"), (5, "REJECTED")]:
    form = dict(start=today + dt.timedelta(days=offset), end=today + dt.timedelta(days=offset+1),
                reason=action.lower() + suffix)
    employee.request("/leave", 302, **form)
    employee.request("/leave", 400, **form)
    rid = record_id(hr.request("/leave"), form["reason"], r'name="id" value="(\d+)"')
    decision = dict(action=action, id=rid, employee=uid)
    employee.request("/leave", 400, **decision)
    hr.request("/leave", 302, **decision)
    hr.request("/leave", 400, **decision)
    assert action in employee.request("/leave")
assert "3 calendar days" in employee.request("/leave")
for report in ["balances", "attendance", "leave"]:
    assert "Employee Tester" in hr.request("/reports?type=" + report)
admin.request("/permissions", 302, role="HR", permission="reports", enabled="false")
hr.request("/reports?type=balances", 403)
admin.request("/permissions", 302, role="HR", permission="reports", enabled="true")
hr.request("/reports")
employee.request("/logout", 302, submit="true")
employee.login(employee_email)
assert "Logout" in employee.request("/activity")
employee.request("/settings/password", 302, oldPassword=password, newPassword=password+"2")
employee.request("/dashboard", 302)
employee.login(employee_email, password, 401)
employee.login(employee_email, password+"2")
hr.request("/employees/edit", 302, id=uid, **(person | {"status": "INACTIVE"}))
employee.request("/dashboard", 302)
employee.login(employee_email, password+"2", 401)
hr.request("/employees/edit", 302, id=uid, **person)
employee.login(employee_email, password+"2")
assert "Leave APPROVED" in admin.request("/audit")
assert "Logout" in admin.request("/activity")
for account in [uid, hr_id]:
    admin.request("/users/delete", 302, id=account)
for kind, key in [("departments", department), ("designations", designation)]:
    admin.request("/organization", 302, kind=kind, id=key, action="remove")
print("PASS all three portals, permissions, employee lifecycle, shifts, leave, CSV, history and audit")
