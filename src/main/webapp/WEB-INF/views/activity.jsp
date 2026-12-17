<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="${audit?'Audit log':'Login history'}"/>
<%@ include file="header.jspf" %>
<h1>${title}</h1><p class="muted">${admin?'All accounts':'Your account'} · UTC</p>
<section class="panel table-wrap"><table><thead><tr><th>Time</th><th>Account</th><th>Event</th><c:if test="${audit}"><th>Details</th></c:if></tr></thead>
<tbody><c:forEach items="${events}" var="e"><tr><td>${e.moment}</td><td><c:out value="${e.name}" default="Deleted"/> #${e.person}</td>
<td><c:out value="${e.event}"/></td><c:if test="${audit}"><td><c:out value="${e.detail}"/></td></c:if></tr></c:forEach></tbody></table>
<c:if test="${empty events}"><p>No activity yet.</p></c:if></section>
</main></div></body></html>
