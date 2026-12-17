<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!doctype html>
<html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Sign in | Nexora HRMS</title><link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/style.css"></head>
<body class="auth-page"><main class="auth-card">
<div class="brand"><span class="brand-icon">N</span> Nexora HRMS</div>
<p class="eyebrow">WORKSPACE ACCESS</p><h1>Welcome back</h1><p class="muted">Use your work email to access your portal.</p>
<c:if test="${not empty error}"><p class="alert" role="alert"><c:out value="${error}"/></p></c:if>
<form method="post" action="${pageContext.request.contextPath}/login">
<input type="hidden" name="csrf" value="${csrf}">
<label for="email">Work email</label><input id="email" type="email" name="email" required maxlength="255" autocomplete="username" placeholder="name@company.com">
<label for="password">Password</label><input id="password" type="password" name="password" required autocomplete="current-password" placeholder="Enter your password">
<button type="submit" class="button primary wide">Sign in</button>
</form><p class="hint">Access is limited to authorized team members.</p>
</main></body></html>
