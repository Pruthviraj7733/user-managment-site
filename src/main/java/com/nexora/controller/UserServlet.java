package com.nexora.controller;

import com.nexora.dao.Sql;
import com.nexora.filter.CsrfFilter;
import com.nexora.model.User;
import com.nexora.service.*;
import com.nexora.util.Fields;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class UserServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res) throws IOException,ServletException {
        dispatch(req,res,false);
    }

    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res) throws IOException,ServletException {
        dispatch(req,res,true);
    }

    private void dispatch(HttpServletRequest r,HttpServletResponse s,boolean post) throws IOException,ServletException {
        String path=r.getServletPath();
        User actor=(User)r.getAttribute("currentUser");
        Fields fields=new Fields(r.getParameterMap());
        try {
            String destination=Sql.transaction(db -> {
                Access access=Access.load(db,actor,post);
                if (!access.allows(path,post)) throw new SecurityException();
                r.setAttribute("access",access);
                r.setAttribute("directory",actor.isAdmin()?"/users":"/employees");
                if (post) return change(db,access,path,fields);
                return prepare(db,actor,path,r,fields);
            });
            if (post) {
                if (destination.equals("/login")) s.addCookie(CsrfFilter.cookie(r,"NEXORA_SESSION","",0));
                s.sendRedirect(r.getContextPath()+destination);
            } else if (destination.equals("csv")) {
                s.setContentType("text/csv;charset=UTF-8");
                s.setHeader("Content-Disposition","attachment; filename=nexora-"+fields.get("type")+".csv");
                s.getWriter().write((String)r.getAttribute("csv"));
            } else {
                r.getRequestDispatcher("/WEB-INF/views/"+destination+".jsp").forward(r,s);
            }
        } catch (SecurityException e) {
            s.sendError(403);
        } catch (IllegalArgumentException e) {
            invalid(r,s,e.getMessage());
        } catch (SQLException e) {
            switch (String.valueOf(e.getSQLState())) {
                case "23505" -> invalid(r,s,"A matching email, name or shift already exists.");
                case "23503" -> invalid(r,s,"Check references. Reassign team members before removing this entry.");
                case "23514","22008","40P01" -> invalid(r,s,"Check the values and try again.");
                default -> throw new ServletException("Database operation failed",e);
            }
        }
    }

    private void invalid(HttpServletRequest r,HttpServletResponse s,String message) throws IOException,ServletException {
        s.setStatus(400);
        r.setAttribute("error",message);
        r.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(r,s);
    }

    private String change(Sql db,Access access,String path,Fields f) throws SQLException {
        User actor=access.user();
        Directory directory=new Directory(db,actor);
        switch (path) {
            case "/users/create", "/users/edit", "/employees/create", "/employees/edit" -> {
                directory.save(f,path.endsWith("/create"));
                return actor.isAdmin()?"/users":"/employees";
            }
            case "/users/delete" -> { directory.delete(f.id("id")); return "/users"; }
            case "/settings/profile" -> { directory.profile(f); return "/settings"; }
            case "/settings/password" -> { directory.password(f); return "/login"; }
            case "/organization" -> directory.organization(f);
            case "/permissions" -> access.change(db,f.get("role"),f.get("permission"),"true".equals(f.get("enabled")));
            case "/attendance" -> {
                var time=new Timekeeping(db,actor);
                if (actor.isEmployee()) time.clock(f.get("action"));
                else time.adjust(f);
            }
            case "/leave" -> {
                var leave=new Leave(db,actor);
                if (actor.isEmployee()) leave.apply(f);
                else leave.manage(f);
            }
            default -> throw new SecurityException();
        }
        return path;
    }

    private String prepare(Sql db,User actor,String path,HttpServletRequest r,Fields f) throws SQLException {
        Directory people=new Directory(db,actor);
        Timekeeping time=new Timekeeping(db,actor);
        Leave leave=new Leave(db,actor);
        LocalDate today=LocalDate.now(ZoneOffset.UTC);
        r.setAttribute("today",today);
        r.setAttribute("dateLabel",today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy",Locale.ENGLISH)));
        switch (path) {
            case "/dashboard" -> {
                r.setAttribute("profile",people.find(actor.getId()));
                if (actor.isEmployee()) {
                    r.setAttribute("shift",time.summary());
                    r.setAttribute("recent",db.rows("""
                        SELECT first_day,last_day,days,state FROM leave_requests
                        WHERE user_id=? ORDER BY id DESC LIMIT 4
                        """,actor.getId()));
                } else {
                    r.setAttribute("stats",db.one("""
                        SELECT count(*) AS total,count(*) FILTER (WHERE status='ACTIVE') AS active,
                        count(*) FILTER (WHERE status='INACTIVE') AS inactive FROM users
                        """+(actor.isAdmin()?"":" WHERE role IN ('USER','EMPLOYEE')")));
                    r.setAttribute("hostname",System.getenv().getOrDefault("HOSTNAME","local"));
                }
                return "dashboard";
            }
            case "/users", "/employees" -> { r.setAttribute("users",people.list()); return "users"; }
            case "/users/edit","/users/create","/employees/edit","/employees/create","/organization" -> {
                r.setAttribute("departments",db.rows("SELECT * FROM departments ORDER BY name"));
                r.setAttribute("designations",db.rows("SELECT * FROM designations ORDER BY name"));
                if (path.equals("/organization")) return "organization";
                if (path.endsWith("/edit")) r.setAttribute("user",people.editable(f.id("id")));
                r.setAttribute("managers",db.rows("SELECT id,name FROM users WHERE status='ACTIVE' ORDER BY name"));
                return "user-form";
            }
            case "/settings" -> { r.setAttribute("profile",people.find(actor.getId())); return "settings"; }
            case "/permissions" -> {
                r.setAttribute("permissions",db.rows("SELECT * FROM role_permissions ORDER BY role,permission"));
                return "permissions";
            }
            case "/activity", "/audit" -> {
                boolean audit=path.equals("/audit");
                String query=audit?"""
                    SELECT a.actor_id AS person,u.name,a.action AS event,a.detail,
                           to_char(a.occurred_at,'YYYY-MM-DD HH24:MI:SS') AS moment
                    FROM audit_log a LEFT JOIN users u ON u.id=a.actor_id
                    """:"""
                    SELECT a.user_id AS person,u.name,a.event,
                           to_char(a.occurred_at,'YYYY-MM-DD HH24:MI:SS') AS moment
                    FROM access_events a LEFT JOIN users u ON u.id=a.user_id
                    """;
                r.setAttribute("audit",audit);
                r.setAttribute("events",actor.isAdmin()?db.rows(query+" ORDER BY a.id DESC")
                        :db.rows(query+" WHERE a.user_id=? ORDER BY a.id DESC",actor.getId()));
                return "activity";
            }
            case "/attendance","/leave" -> {
                if (actor.isEmployee()) {
                    r.setAttribute("profile",people.find(actor.getId()));
                    r.setAttribute("shift",time.summary());
                } else if (!actor.isAdmin()) {
                    r.setAttribute("employees",db.rows("SELECT id,name,leave_days FROM users u"+Directory.EMPLOYEES+" ORDER BY name"));
                }
                if (path.equals("/attendance")) {
                    r.setAttribute("shifts",time.history());
                    return "attendance";
                }
                r.setAttribute("requests",leave.requests());
                return "leave";
            }
            case "/reports" -> {
                if (f.get("type").isEmpty()) return "reports";
                var rows=switch(f.get("type")) {
                    case "attendance" -> time.history();
                    case "leave" -> leave.requests();
                    case "balances" -> db.rows("SELECT id,name,leave_days FROM users u"+Directory.EMPLOYEES+" ORDER BY id");
                    default -> throw new IllegalArgumentException("Unknown report.");
                };
                r.setAttribute("csv",Reports.csv(rows));
                return "csv";
            }
            default -> throw new SecurityException();
        }
    }
}
