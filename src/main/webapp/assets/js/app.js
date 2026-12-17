document.addEventListener("DOMContentLoaded", () => {
  const search=document.querySelector("#userSearch");
  const role=document.querySelector("#roleFilter");
  const status=document.querySelector("#statusFilter");
  const rows=[...document.querySelectorAll("[data-user-row]")];
  const empty=document.querySelector("#emptyState");
  const result=document.querySelector("#resultCount");

  function filter(){
    if(!search)return;
    const q=search.value.trim().toLowerCase();
    let count=0;
    rows.forEach(row=>{
      const match=row.cells[0].textContent.toLowerCase().includes(q)||row.cells[1].textContent.toLowerCase().includes(q);
      const visible=match&&(!role.value||row.dataset.role===role.value)&&(!status.value||row.dataset.status===status.value);
      row.hidden=!visible;
      if(visible)count++;
    });
    if(empty)empty.hidden=count>0;
    if(result)result.textContent=count+" of "+rows.length+" user(s) shown";
  }
  [search,role,status].forEach(control=>control?.addEventListener("input",filter));
  filter();

  document.querySelectorAll(".delete-form").forEach(form=>{
    form.addEventListener("submit",e=>{if(!confirm("Permanently delete this account?"))e.preventDefault();});
  });

  document.querySelector("#exportCsv")?.addEventListener("click",()=>{
    const safe=s=>{
      let value=String(s).trim();
      if(/^[=+@\-\t\r\n]/.test(value))value="'"+value;
      return '"'+value.replaceAll('"','""')+'"';
    };
    const lines=[["Name","Email","Role","Status","Created"].map(safe).join(",")];
    rows.filter(row=>!row.hidden).forEach(row=>lines.push([...row.cells].slice(0,5).map(cell=>safe(cell.textContent)).join(",")));
    const url=URL.createObjectURL(new Blob([lines.join("\r\n")],{type:"text/csv;charset=utf-8"}));
    const a=document.createElement("a");a.href=url;a.download="nexora-users.csv";a.click();
    setTimeout(()=>URL.revokeObjectURL(url),1000);
  });
});

const links = [...document.querySelectorAll("nav a")];
for (const link of links) {
  if (location.pathname === link.pathname || location.pathname.startsWith(link.pathname + "/")) {
    link.setAttribute("aria-current", "page");
    link.parentElement.scrollLeft = Math.max(0, link.offsetLeft - 24);
  }
}
