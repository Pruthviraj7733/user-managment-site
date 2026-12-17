<%@ page contentType="text/html;charset=UTF-8" session="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="title" value="Reports"/>
<%@ include file="header.jspf" %>
<h1>Reports</h1><p class="muted">Download CSV files for all dates. Times are in UTC.</p>
<section class="panel"><h2>Employee reports</h2>
<a class="line" href="?type=attendance">Attendance and hours <span>↓ CSV</span></a>
<a class="line" href="?type=leave">Leave applications and decisions <span>↓ CSV</span></a>
<a class="line" href="?type=balances">Available leave balances <span>↓ CSV</span></a></section>
</main></div></body></html>
