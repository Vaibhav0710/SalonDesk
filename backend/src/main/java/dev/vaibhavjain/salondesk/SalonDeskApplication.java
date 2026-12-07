package dev.vaibhavjain.salondesk;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SalonDeskApplication {

    public static void main(String[] args) {
        SpringApplication.run(SalonDeskApplication.class, args);
    }
}
