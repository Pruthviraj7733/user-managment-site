package com.nexora.health;

import com.nexora.config.DatabaseConnection;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HealthServlet extends HttpServlet {
    private static final Logger LOGGER=LoggerFactory.getLogger(HealthServlet.class);
    @Override protected void doGet(HttpServletRequest r,HttpServletResponse s)throws IOException{
        s.setContentType("text/plain;charset=UTF-8");
        s.setHeader("Cache-Control","no-store");
        String path=r.getServletPath();
        if("/health/live".equals(path)){s.setStatus(200);s.getWriter().write("UP");return;}
        try(Connection c=DatabaseConnection.getConnection();PreparedStatement p=c.prepareStatement("SELECT 1 FROM role_permissions LIMIT 1")){
            p.setQueryTimeout(2);
            try(ResultSet ignored=p.executeQuery()){s.setStatus(200);s.getWriter().write("READY");}
        }catch(Exception e){LOGGER.error("Database readiness probe failed",e);s.setStatus(503);s.getWriter().write("NOT_READY");}
    }
}
