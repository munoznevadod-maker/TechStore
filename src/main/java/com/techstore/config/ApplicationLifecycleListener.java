package com.techstore.config;

import com.techstore.dao.jdbc.JdbcUsuarioDao;
import com.techstore.service.BCryptPasswordHasher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public class ApplicationLifecycleListener implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext context = event.getServletContext();
        context.setSessionTimeout(30);
        context.getSessionCookieConfig().setHttpOnly(true);
        context.getSessionCookieConfig().setSecure(Boolean.parseBoolean(System.getenv("SESSION_COOKIE_SECURE")));

        var dataSource = DatabaseConfig.getDataSource();
        DatabaseMigration.aplicar(dataSource);
        AdminBootstrap.inicializar(new JdbcUsuarioDao(dataSource), new BCryptPasswordHasher(), System.getenv());
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        DatabaseConfig.close();
    }
}