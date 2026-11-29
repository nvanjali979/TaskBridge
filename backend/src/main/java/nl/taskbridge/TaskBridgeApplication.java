package nl.taskbridge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TaskBridgeApplication {

    public static void main(String[] args) {
        SpringApplication.run(TaskBridgeApplication.class, args);
    }
}
