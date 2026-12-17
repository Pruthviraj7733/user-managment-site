<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="Profile and security"/>
<%@ include file="header.jspf" %>
<h1>${title}</h1>
<section class="panel"><h2><c:out value="${profile.name}"/></h2>
<p><c:out value="${profile.email}"/> · ${currentUser.portal} · ${profile.status}</p>
<p class="muted">Department · <c:out value="${profile.department}" default="—"/> &nbsp; / &nbsp; Designation · <c:out value="${profile.designation}" default="—"/> &nbsp; / &nbsp; Manager · <c:out value="${profile.manager}" default="—"/></p>
<form method="post" action="${base}/settings/profile"><input type="hidden" name="csrf" value="${csrf}">
<c:set var="contactLocked" value="${employee and not access.has('profile')}"/>
<div class="grid"><label>Phone<input name="phone" ${contactLocked?'readonly':''} maxlength="32" value="<c:out value='${profile.phone}'/>"></label>
<label>Address<input name="address" ${contactLocked?'readonly':''} maxlength="250" value="<c:out value='${profile.address}'/>"></label></div>
<c:if test="${not employee or access.has('profile')}"><button>Save contact details</button></c:if></form></section>
<section class="panel"><h2>Change password</h2><p class="muted">Changing your password signs out all active sessions.</p>
<form method="post" action="${base}/settings/password"><input type="hidden" name="csrf" value="${csrf}">
<div class="grid"><label>Current password<input name="oldPassword" type="password" required autocomplete="current-password"></label>
<label>New password<input name="newPassword" type="password" minlength="12" required autocomplete="new-password" placeholder="At least 12 characters"></label></div>
<button>Update password</button></form></section>
</main></div></body></html>
