<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="Role permissions"/>
<%@ include file="header.jspf" %>
<h1>Role permissions</h1><p class="muted">Assign roles in Team members. Changes apply from the next request.</p>
<c:set var="labels" value="${{'clock':'Clock in and out','apply':'Apply for leave','profile':'Edit personal contact details','organization':'Manage departments and designations','people':'Onboard, edit and offboard employees','time':'View and correct working hours','review':'Review leave and set balances','reports':'Download HR reports'}}"/>
<c:forEach items="HR,EMPLOYEE" var="role">
<section class="panel"><h2>${role eq 'HR'?'HR':'Employee'}</h2>
<c:forEach items="${permissions}" var="p"><c:if test="${role eq p.role}">
<form method="post" class="line"><input type="hidden" name="csrf" value="${csrf}"><input type="hidden" name="role" value="${p.role}">
<input type="hidden" name="permission" value="${p.permission}">
<span>${labels[p.permission]}</span><button class="${p.enabled?'secondary':''}" name="enabled" value="${not p.enabled}">${p.enabled?'Disable':'Enable'}</button></form>
</c:if></c:forEach></section></c:forEach>
</main></div></body></html>
