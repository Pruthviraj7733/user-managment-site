package com.nexora.filter;

import com.nexora.service.AuthService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class CsrfFilter implements Filter {
    public static Cookie cookie(HttpServletRequest request,String name,String value,int age) {
        Cookie c=new Cookie(name,value);
        c.setPath(request.getContextPath().isEmpty()?"/":request.getContextPath());
        c.setHttpOnly(true);
        c.setSecure(Boolean.parseBoolean(System.getenv().getOrDefault("COOKIE_SECURE","true")));
        c.setAttribute("SameSite","Strict");
        c.setMaxAge(age);
        return c;
    }

    @Override public void doFilter(ServletRequest req,ServletResponse res,FilterChain chain) throws IOException,ServletException {
        HttpServletRequest r=(HttpServletRequest)req;
        HttpServletResponse s=(HttpServletResponse)res;
        r.setCharacterEncoding("UTF-8");
        s.setHeader("X-Content-Type-Options","nosniff");
        s.setHeader("X-Frame-Options","DENY");
        s.setHeader("Referrer-Policy","strict-origin-when-cross-origin");
        s.setHeader("Content-Security-Policy","default-src 'self'; frame-ancestors 'none'; form-action 'self'; base-uri 'none'");
        String existing=AuthenticationFilter.cookie(r,"NEXORA_CSRF");
        boolean valid=existing!=null&&existing.matches("[A-Za-z0-9_-]{43}");
        if(!"GET".equals(r.getMethod())&&!"HEAD".equals(r.getMethod())){
            String supplied=r.getParameter("csrf");
            if(!valid||supplied==null||!MessageDigest.isEqual(existing.getBytes(StandardCharsets.UTF_8),supplied.getBytes(StandardCharsets.UTF_8))){
                s.sendError(403,"Invalid CSRF token");return;
            }
        }
        String csrf=valid?existing:AuthService.token();
        if(!valid)s.addCookie(cookie(r,"NEXORA_CSRF",csrf,-1));
        r.setAttribute("csrf",csrf);
        chain.doFilter(req,res);
    }
}
