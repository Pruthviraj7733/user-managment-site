package com.nexora.controller;

import com.nexora.model.User;
import com.nexora.service.AuthService;
import com.nexora.service.UserService;
import com.nexora.util.PasswordUtil;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;

public class UserServlet extends HttpServlet {
    private final UserService service=new UserService();
    private final AuthService auth=new AuthService();
    private void view(HttpServletRequest r,HttpServletResponse s,String file)throws ServletException,IOException{
        r.getRequestDispatcher("/WEB-INF/views/"+file+".jsp").forward(r,s);
    }
    @Override protected void doGet(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        try {
            switch(r.getServletPath()){
                case "/dashboard" -> {
                    r.setAttribute("total",service.getTotalUsers());
                    r.setAttribute("active",service.getActiveUsers());
                    r.setAttribute("inactive",service.getInactiveUsers());
                    r.setAttribute("hostname",System.getenv().getOrDefault("HOSTNAME","local"));
                    view(r,s,"dashboard");
                }
                case "/users" -> {r.setAttribute("users",service.getAllUsers());view(r,s,"users");}
                case "/users/create" -> view(r,s,"user-form");
                case "/users/edit" -> {
                    var id=Long.valueOf(r.getParameter("id"));
                    var user=service.getUserById(id);
                    if(user.isEmpty()){s.sendError(404);return;}
                    r.setAttribute("user",user.get());view(r,s,"user-form");
                }
                case "/settings" -> view(r,s,"settings");
                default -> s.sendError(404);
            }
        } catch(IllegalArgumentException e){s.sendError(400,"Invalid user ID");}
          catch(SQLException e){throw new ServletException("User service unavailable",e);}
    }

    @Override protected void doPost(HttpServletRequest r,HttpServletResponse s)throws ServletException,IOException{
        try {
            String path=r.getServletPath();
            User actor=(User)r.getAttribute("currentUser");
            if("/settings/password".equals(path)){
                if(!PasswordUtil.verifyPassword(r.getParameter("oldPassword"),new com.nexora.dao.UserDAO().getUserByEmail(actor.getEmail()).orElseThrow().getPasswordHash()))
                    throw new IllegalArgumentException("Current password is incorrect");
                service.updatePassword(actor.getId(),r.getParameter("newPassword"));
                auth.revokeUserSessions(actor.getId());
                s.addCookie(com.nexora.filter.CsrfFilter.cookie(r,"NEXORA_SESSION","",0));
                s.sendRedirect(r.getContextPath()+"/login");return;
            }
            if(!actor.isAdmin()){s.sendError(403);return;}
            String name=r.getParameter("name"),email=r.getParameter("email"),role=r.getParameter("role"),status=r.getParameter("status");
            if("/users/create".equals(path)){
                service.createUser(name,email,r.getParameter("password"),role,status);
            }else if("/users/edit".equals(path)||"/users/delete".equals(path)){
                Long id=Long.valueOf(r.getParameter("id"));
                if(actor.getId().equals(id)){s.sendError(400,"Cannot modify own account from user management");return;}
                boolean changed="/users/delete".equals(path)?service.deleteUser(id):service.updateUser(id,name,email,role,status);
                if(!changed){s.sendError(404);return;}
            }else{s.sendError(405);return;}
            s.sendRedirect(r.getContextPath()+"/users");
        } catch(IllegalArgumentException e){
            s.setStatus(400);r.setAttribute("error",e.getMessage());view(r,s,"error");
        } catch(SQLException e){throw new ServletException("User update failed",e);}
    }
}
