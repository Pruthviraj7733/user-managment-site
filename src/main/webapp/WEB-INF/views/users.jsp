<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="${currentUser.admin?'Team members':'Employees'}"/>
<%@ include file="header.jspf" %>
<div class="row intro"><div><h1>${title}</h1><p class="muted">${admin?'Manage accounts, roles and access.':'Edit an employee and select Inactive to offboard.'}</p></div>
<a class="button" href="${base}${directory}/create">+ ${admin?'Add account':'Onboard employee'}</a></div>
<section class="panel"><div class="filters">
<input id="userSearch" aria-label="Search" placeholder="Search name or email">
<select id="roleFilter" aria-label="Role"><option value="">All roles</option><option value="EMPLOYEE">Employee</option>
<c:if test="${admin}"><option value="ADMIN">Administrator</option><option value="HR">HR</option></c:if></select>
<select id="statusFilter" aria-label="Status"><option value="">All statuses</option><option value="ACTIVE">Active</option><option value="INACTIVE">Inactive</option></select>
<c:if test="${admin or access.has('reports')}"><button type="button" id="exportCsv" class="secondary">Export CSV</button></c:if></div>
<div class="table-wrap"><table id="usersTable"><thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Status</th><th>Created</th><th>Department</th><th>Actions</th></tr></thead><tbody>
<c:forEach var="user" items="${users}">
<c:set var="displayRole" value="${user.role eq 'USER'?'EMPLOYEE':user.role}"/>
<tr data-user-row data-role="${displayRole}" data-status="${user.status}">
<td><strong><c:out value="${user.name}"/></strong></td><td><c:out value="${user.email}"/></td><td>${displayRole}</td>
<td><span class="pill ${user.status}">${user.status}</span></td><td>${user.created}</td><td><c:out value="${user.department}" default="—"/></td>
<td><c:choose><c:when test="${user.id ne currentUser.id}"><a href="${base}${directory}/edit?id=${user.id}">Edit</a>
<c:if test="${admin}"><form class="inline delete-form" method="post" action="${base}/users/delete">
<input type="hidden" name="csrf" value="${csrf}"><input type="hidden" name="id" value="${user.id}">
<button class="link-button danger">Delete</button></form></c:if></c:when><c:otherwise>Your account</c:otherwise></c:choose></td></tr>
</c:forEach></tbody></table></div><p id="emptyState" class="muted" hidden>No matching accounts.</p><p id="resultCount" class="hint"></p></section>
</main></div></body></html>
