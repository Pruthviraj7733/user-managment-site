<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="Organization"/>
<%@ include file="header.jspf" %>
<h1>Organization</h1><p class="muted">Set up departments and job titles for the employee directory.</p>
<div class="grid"><c:forEach items="departments,designations" var="kind">
<section class="panel"><h2>${kind eq 'departments'?'Departments':'Designations'}</h2>
<form class="line" method="post"><input type="hidden" name="csrf" value="${csrf}"><input type="hidden" name="kind" value="${kind}">
<input name="name" required maxlength="100" placeholder="New name" aria-label="New name"><button>Add</button></form>
<c:forEach items="${requestScope[kind]}" var="d">
<form class="line" method="post"><input type="hidden" name="csrf" value="${csrf}"><input type="hidden" name="kind" value="${kind}"><input type="hidden" name="id" value="${d.id}">
<input aria-label="Name" name="name" required maxlength="100" value="<c:out value='${d.name}'/>">
<button class="link-button">Save</button><button class="link-button danger" name="action" value="remove">Remove</button></form>
</c:forEach></section></c:forEach></div>
</main></div></body></html>
