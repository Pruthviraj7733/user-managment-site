package com.nexora.filter;

import com.nexora.model.User;
import com.nexora.service.AuthService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Optional;

public class AuthenticationFilter implements Filter {
    private final AuthService auth=new AuthService();
    public static String cookie(HttpServletRequest request,String name){
        if(request.getCookies()!=null)for(Cookie c:request.getCookies())if(name.equals(c.getName()))return c.getValue();
        return null;
    }

    @Override public void doFilter(ServletRequest req,ServletResponse res,FilterChain chain) throws IOException,ServletException {
        HttpServletRequest r=(HttpServletRequest)req;
        HttpServletResponse s=(HttpServletResponse)res;
        String path=r.getServletPath();
        if("/login".equals(path)||path.startsWith("/assets/")||path.startsWith("/health/")) {
            chain.doFilter(req,res);return;
        }
        s.setHeader("Cache-Control","no-store");
        try {
            Optional<User> user=auth.authenticate(cookie(r,"NEXORA_SESSION"));
            if(user.isEmpty()) {s.sendRedirect(r.getContextPath()+"/login");return;}
            r.setAttribute("currentUser",user.get());
            if(path.startsWith("/users")&&!user.get().isAdmin()){s.sendError(403);return;}
            chain.doFilter(req,res);
        } catch(SQLException e){throw new ServletException("Database request failed",e);}
    }
}
