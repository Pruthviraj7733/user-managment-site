package com.nexora.config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;

public class ApplicationLifecycle implements ServletContextListener {
    @Override public void contextInitialized(ServletContextEvent e){DatabaseConnection.initialize();}
    @Override public void contextDestroyed(ServletContextEvent e){DatabaseConnection.shutdown();}
}
