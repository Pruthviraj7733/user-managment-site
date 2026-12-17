package com.nexora.controller;

import com.nexora.service.AuthService;
import com.nexora.filter.AuthenticationFilter;
import com.nexora.filter.CsrfFilter;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;

public class AuthServlet extends HttpServlet {
    private final AuthService auth=new AuthService();
    @Override protected void doGet(HttpServletRequest req,HttpServletResponse res) throws IOException,ServletException {
        if(!"/login".equals(req.getServletPath())){res.sendError(405);return;}
        res.setHeader("Cache-Control","no-store");
        req.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(req,res);
    }
    @Override protected void doPost(HttpServletRequest req,HttpServletResponse res) throws IOException,ServletException {
        try {
            if("/logout".equals(req.getServletPath())){
                auth.logout(AuthenticationFilter.cookie(req,"NEXORA_SESSION"));
                res.addCookie(CsrfFilter.cookie(req,"NEXORA_SESSION","",0));
                res.addCookie(CsrfFilter.cookie(req,"NEXORA_CSRF","",0));
                res.sendRedirect(req.getContextPath()+"/login");return;
            }
            if(!"/login".equals(req.getServletPath())){res.sendError(405);return;}
            var session=auth.login(req.getParameter("email"),req.getParameter("password"));
            if(session.isEmpty()){
                res.setStatus(401);req.setAttribute("error","Invalid email or password");
                doGet(req,res);return;
            }
            auth.logout(AuthenticationFilter.cookie(req,"NEXORA_SESSION"));
            res.addCookie(CsrfFilter.cookie(req,"NEXORA_SESSION",session.get(),28800));
            res.addCookie(CsrfFilter.cookie(req,"NEXORA_CSRF",AuthService.token(),-1));
            res.sendRedirect(req.getContextPath()+"/dashboard");
        } catch(SQLException e){throw new ServletException("Authentication service unavailable",e);}
    }
}
