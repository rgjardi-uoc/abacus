package com.abacus.users;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class UsersApplication {

    private static final Logger LOGGER = LoggerFactory.getLogger(UsersApplication.class);

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(UsersApplication.class);
        application.setLogStartupInfo(false);
        application.run(args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        LOGGER.info("Servicio de usuarios iniciado correctamente");
    }
}
