<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!doctype html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Dashboard | Nexora</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"></head>
<body><header class="topbar"><a class="brand" href="${pageContext.request.contextPath}/dashboard"><span class="brand-icon">N</span> NEXORA</a>
<nav><a class="active" href="${pageContext.request.contextPath}/dashboard">Dashboard</a>
<c:if test="${currentUser.admin}"><a href="${pageContext.request.contextPath}/users">Users</a></c:if>
<a href="${pageContext.request.contextPath}/settings">Settings</a>
<form method="post" action="${pageContext.request.contextPath}/logout"><input type="hidden" name="csrf" value="${csrf}"><button type="submit" class="link-button">Sign out</button></form></nav></header>
<main class="content"><div class="page-head"><div><p class="eyebrow">OVERVIEW</p><h1>Dashboard</h1><p class="muted">Welcome back, <c:out value="${currentUser.name}"/>.</p></div><span class="pill"><c:out value="${currentUser.role}"/></span></div>
<section class="stats">
<article class="stat"><span>Total users</span><strong><c:out value="${total}"/></strong><small>All accounts</small></article>
<article class="stat"><span>Active users</span><strong><c:out value="${active}"/></strong><small>Enabled accounts</small></article>
<article class="stat"><span>Inactive users</span><strong><c:out value="${inactive}"/></strong><small>Disabled accounts</small></article></section>
<section class="panel"><div class="panel-head"><div><p class="eyebrow">INFRASTRUCTURE</p><h2>Runtime information</h2></div><span class="pill green">Database connected</span></div>
<div class="details"><div><span>Serving Pod</span><strong><c:out value="${hostname}"/></strong></div><div><span>Application version</span><strong>1.0.0</strong></div><div><span>Database</span><strong>PostgreSQL</strong></div><div><span>Deployment</span><strong>Kubernetes</strong></div></div></section>
<c:if test="${currentUser.admin}"><section class="panel"><h2>Quick actions</h2><p class="muted">Manage members and their access.</p><a class="button primary" href="${pageContext.request.contextPath}/users/create">Add new user</a> <a class="button secondary" href="${pageContext.request.contextPath}/users">View all users</a></section></c:if>
</main></body></html>
