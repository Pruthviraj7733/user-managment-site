<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="Attendance"/>
<%@ include file="header.jspf" %>
<h1>Attendance</h1><p class="muted">Shift times and working hours · UTC</p>
<c:if test="${employee}"><section class="panel"><%@ include file="clock.jspf" %></section></c:if>
<c:if test="${access.has('time')}">
<section class="panel"><h2>Add or correct hours</h2>
<p class="muted">Saving replaces the shift for the selected employee and start date.</p>
<form method="post"><input type="hidden" name="csrf" value="${csrf}">
<div class="grid"><label>Employee<select name="employee" required><option value="">Select employee</option>
<c:forEach items="${employees}" var="person"><option value="${person.id}"><c:out value="${person.name}"/> #${person.id}</option></c:forEach></select></label>
<label>Clock in<input type="datetime-local" required name="start"></label>
<label>Clock out<input type="datetime-local" required name="end"></label></div>
<button>Save hours</button></form></section></c:if>
<section class="panel table-wrap"><h2>Shift history</h2><table><thead><tr><th>Employee</th><th>Clock in</th><th>Clock out</th><th>Hours</th></tr></thead>
<tbody><c:forEach items="${shifts}" var="a"><tr><td><c:out value="${a.name}"/> #${a.user_id}</td><td>${a.start_time}</td><td><c:out value="${a.end_time}" default="In progress"/></td><td>${a.hours}</td></tr></c:forEach></tbody></table>
<c:if test="${empty shifts}"><p class="muted">No shifts recorded yet.</p></c:if></section>
</main></div></body></html>
