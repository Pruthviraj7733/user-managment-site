<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="Dashboard"/>
<%@ include file="header.jspf" %>
<div class="row intro"><div><p class="eyebrow">Dashboard</p>
<h1>Welcome back, <c:out value="${currentUser.name}"/></h1><p class="muted">${dateLabel}</p></div>
<c:if test="${admin or access.has('people')}"><a class="button" href="${base}${directory}/create">+ ${admin?'Add account':'Onboard employee'}</a></c:if>
</div>
<c:choose><c:when test="${employee}">
<section class="stats">
<article class="stat"><span>Hours this week</span><strong>${shift.hours}</strong><small>Since Monday · UTC</small></article>
<article class="stat"><span>Leave available</span><strong>${profile.leave_days}</strong><small>Calendar days</small></article>
<article class="stat"><span>Reporting manager</span><h2><c:out value="${profile.manager}" default="Unassigned"/></h2><small><c:out value="${profile.department}" default="No department"/></small></article>
</section>
<section class="panel"><%@ include file="clock.jspf" %></section>
<section class="panel"><div class="row"><h2>Recent leave</h2><a href="${base}/leave">My leave →</a></div>
<c:forEach var="item" items="${recent}"><div class="line">${item.first_day} – ${item.last_day} · ${item.days} days <span class="pill ${item.state}">${item.state}</span></div></c:forEach>
<c:if test="${empty recent}"><p class="muted">You have no leave requests.</p></c:if></section>
</c:when><c:otherwise>
<section class="stats">
<article class="stat"><span>Total ${admin?'users':'employees'}</span><strong>${stats.total}</strong><small>All accounts</small></article>
<article class="stat"><span>Active</span><strong>${stats.active}</strong><small>Enabled accounts</small></article>
<article class="stat"><span>Inactive</span><strong>${stats.inactive}</strong><small>Disabled accounts</small></article>
</section>
<section class="panel"><h2>Quick actions</h2>
<c:if test="${admin or access.has('people')}"><a class="line" href="${base}${directory}">Manage team members <span>→</span></a></c:if>
<c:if test="${admin or access.has('time')}"><a class="line" href="${base}/attendance">View attendance <span>→</span></a></c:if>
<c:if test="${access.has('review')}"><a class="line" href="${base}/leave">Review leave and balances <span>→</span></a></c:if>
<c:if test="${admin}"><a class="line" href="${base}/permissions">Manage role permissions <span>→</span></a></c:if>
<a class="line" href="${base}/activity">Check login activity <span>→</span></a></section>
<c:if test="${admin}"><section class="panel"><div class="row"><h2>Runtime information</h2><span class="pill ACTIVE">Database connected</span></div>
<p class="muted">Serving Pod · <c:out value="${hostname}"/> &nbsp; / &nbsp; Nexora HRMS 2.0.0 &nbsp; / &nbsp; PostgreSQL</p></section></c:if>
</c:otherwise></c:choose>
</main></div></body></html>
