<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="${empty user?'New account':'Edit account'}"/>
<%@ include file="header.jspf" %>
<h1>${title}</h1>
<form class="panel" method="post" action="${base}${directory}/${empty user?'create':'edit'}">
<input type="hidden" name="csrf" value="${csrf}"><input type="hidden" name="id" value="${user.id}">
<h2>Account details</h2><div class="grid">
<label>Full name<input name="name" required minlength="2" maxlength="100" value="<c:out value='${user.name}'/>"></label>
<label>Work email<input type="email" name="email" required maxlength="255" value="<c:out value='${user.email}'/>"></label>
<c:if test="${empty user}"><label>Initial password<input type="password" name="password" required minlength="12" autocomplete="new-password" placeholder="At least 12 characters"></label></c:if>
<label>Role<select name="role"><option value="${user.role eq 'USER'?'USER':'EMPLOYEE'}">Employee</option>
<c:if test="${admin}"><option value="HR" ${user.role eq 'HR'?'selected':''}>HR</option><option value="ADMIN" ${user.role eq 'ADMIN'?'selected':''}>Administrator</option></c:if></select></label>
<label>Account status<select name="status"><option value="ACTIVE">Active</option><option value="INACTIVE" ${user.status eq 'INACTIVE'?'selected':''}>Inactive · offboard</option></select></label>
<label>Start date<input name="joined" type="date" value="${user.joined_on}"></label>
<c:if test="${not empty user.ended_on}"><p>Offboarded ${user.ended_on}</p></c:if></div>
<h2>Employment and contact</h2><div class="grid">
<label>Department<select name="department"><option value="">Unassigned</option><c:forEach items="${departments}" var="d">
<option value="${d.id}" ${user.department_id eq d.id?'selected':''}><c:out value="${d.name}"/></option></c:forEach></select></label>
<label>Designation<select name="designation"><option value="">Unassigned</option><c:forEach items="${designations}" var="d">
<option value="${d.id}" ${user.designation_id eq d.id?'selected':''}><c:out value="${d.name}"/></option></c:forEach></select></label>
<label>Reporting manager<select name="manager"><option value="">Unassigned</option><c:forEach items="${managers}" var="m">
<c:if test="${user.id ne m.id}"><option value="${m.id}" ${user.manager_id eq m.id?'selected':''}><c:out value="${m.name}"/> #${m.id}</option></c:if></c:forEach></select></label>
<label>Phone<input name="phone" maxlength="32" value="<c:out value='${user.phone}'/>"></label>
<label>Address<input name="address" maxlength="250" value="<c:out value='${user.address}'/>"></label></div>
<div class="actions"><button>Save account</button><a href="${base}${directory}">Cancel</a></div></form>
</main></div></body></html>
