package app.aquahub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AquaHubApplication {
    public static void main(String[] args) {
        SpringApplication.run(AquaHubApplication.class, args);
    }
}
