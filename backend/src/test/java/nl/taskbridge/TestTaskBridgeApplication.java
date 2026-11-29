package nl.taskbridge;

import org.springframework.boot.SpringApplication;

/**
 * Runs the app against a throwaway Testcontainers PostgreSQL instead of docker-compose.
 * Start with: ./mvnw spring-boot:test-run
 */
public class TestTaskBridgeApplication {

    public static void main(String[] args) {
        SpringApplication.from(TaskBridgeApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
