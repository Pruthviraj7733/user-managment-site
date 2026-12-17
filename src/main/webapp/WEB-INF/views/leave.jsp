<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="${currentUser.employee?'My leave':'Leave requests'}"/>
<%@ include file="header.jspf" %>
<h1>${title}</h1>
<c:choose><c:when test="${employee}">
<section class="panel"><h2>${profile.leave_days} calendar days available</h2>
<p class="muted">Both dates count. Your balance changes on approval.</p>
<c:if test="${access.has('apply')}">
<form method="post"><input type="hidden" name="csrf" value="${csrf}">
<div class="grid"><label>First day<input type="date" min="${today}" required name="start"></label>
<label>Last day<input type="date" min="${today}" required name="end"></label>
<label>Reason<input required name="reason" maxlength="500"></label></div>
<button>Apply for leave</button></form></c:if></section>
</c:when><c:otherwise>
<section class="panel"><h2>Manage balances</h2>
<form method="post"><input type="hidden" name="csrf" value="${csrf}">
<div class="grid"><label>Employee and available days<select name="employee" required><option value="">Select employee</option>
<c:forEach items="${employees}" var="person"><option value="${person.id}"><c:out value="${person.name}"/> #${person.id} · ${person.leave_days} days</option></c:forEach></select></label>
<label>New balance in days<input required type="number" min="0" max="3650" name="days"></label></div>
<button name="action" value="balance">Set balance</button></form></section>
</c:otherwise></c:choose>
<section class="panel table-wrap"><h2>Applications</h2><table><thead><tr><th>Employee</th><th>Dates</th><th>Days</th><th>Reason</th><th>Status</th><th>Review</th></tr></thead>
<tbody><c:forEach items="${requests}" var="l"><tr><td><c:out value="${l.name}"/> #${l.user_id}</td>
<td>${l.first_day} – ${l.last_day}</td><td>${l.days}</td><td><c:out value="${l.reason}"/></td>
<td><span class="pill ${l.state}">${l.state}</span></td>
<td><c:choose><c:when test="${not employee and l.state eq 'PENDING'}">
<form method="post" class="actions"><input type="hidden" name="csrf" value="${csrf}"><input type="hidden" name="id" value="${l.id}">
<input type="hidden" name="employee" value="${l.user_id}">
<button name="action" value="APPROVED">Approve</button><button class="link-button danger" name="action" value="REJECTED">Reject</button></form>
</c:when><c:otherwise><c:out value="${l.reviewer}" default="—"/></c:otherwise></c:choose></td></tr></c:forEach></tbody></table>
<c:if test="${empty requests}"><p class="muted">No applications yet.</p></c:if></section>
</main></div></body></html>
