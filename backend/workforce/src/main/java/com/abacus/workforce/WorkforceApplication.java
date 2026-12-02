package com.abacus.workforce;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;

@SpringBootApplication
public class WorkforceApplication {

    private static final Logger LOGGER = LoggerFactory.getLogger(WorkforceApplication.class);

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(WorkforceApplication.class);
        application.setLogStartupInfo(false);
        application.run(args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        LOGGER.info("Servicio de personal iniciado correctamente");
    }
}
