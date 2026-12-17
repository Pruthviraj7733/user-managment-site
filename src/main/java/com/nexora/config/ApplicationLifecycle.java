package com.nexora.config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;

/** DB connections initialize on demand; readiness fails closed until PostgreSQL is reachable. */
public class ApplicationLifecycle implements ServletContextListener {
    @Override public void contextInitialized(ServletContextEvent event) {
        System.out.println("Nexora web context initialized; database readiness checked by health probe");
    }
    @Override public void contextDestroyed(ServletContextEvent event) {
        DatabaseConnection.shutdown();
    }
}
