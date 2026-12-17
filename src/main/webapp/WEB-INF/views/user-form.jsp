<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!doctype html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Manage user | Nexora</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"></head>
<body><header class="topbar"><a class="brand" href="${pageContext.request.contextPath}/dashboard"><span class="brand-icon">N</span> NEXORA</a><nav><a href="${pageContext.request.contextPath}/dashboard">Dashboard</a><a class="active" href="${pageContext.request.contextPath}/users">Users</a><a href="${pageContext.request.contextPath}/settings">Settings</a><form method="post" action="${pageContext.request.contextPath}/logout"><input type="hidden" name="csrf" value="${csrf}"><button class="link-button">Sign out</button></form></nav></header>
<main class="content narrow"><p class="eyebrow">TEAM MANAGEMENT</p><h1>${empty user ? 'Create new user' : 'Edit user'}</h1>
<section class="panel"><form method="post" action="${pageContext.request.contextPath}/users/${empty user ? 'create' : 'edit'}">
<input type="hidden" name="csrf" value="${csrf}"><input type="hidden" name="id" value="${user.id}">
<label for="name">Full name</label><input id="name" name="name" required minlength="2" maxlength="100" value="<c:out value='${user.name}'/>">
<label for="email">Email address</label><input id="email" type="email" name="email" required maxlength="255" value="<c:out value='${user.email}'/>">
<c:if test="${empty user}"><label for="password">Initial password</label><input id="password" type="password" name="password" required minlength="12" autocomplete="new-password"><p class="hint">Use at least 12 characters. Share credentials securely.</p></c:if>
<label for="role">Role</label><select id="role" name="role"><option value="USER" ${user.role eq 'USER' ? 'selected' : ''}>User</option><option value="ADMIN" ${user.role eq 'ADMIN' ? 'selected' : ''}>Administrator</option></select>
<label for="status">Status</label><select id="status" name="status"><option value="ACTIVE" ${user.status eq 'ACTIVE' ? 'selected' : ''}>Active</option><option value="INACTIVE" ${user.status eq 'INACTIVE' ? 'selected' : ''}>Inactive</option></select>
<div class="actions"><button type="submit" class="button primary">Save user</button><a class="button secondary" href="${pageContext.request.contextPath}/users">Cancel</a></div>
</form></section></main></body></html>
