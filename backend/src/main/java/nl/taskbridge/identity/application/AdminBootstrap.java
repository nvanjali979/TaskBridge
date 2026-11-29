package nl.taskbridge.identity.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Creates the configured administrator account on startup if it does not exist yet. */
@Component
class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AdminProperties properties;
    private final AuthService authService;

    AdminBootstrap(AdminProperties properties, AuthService authService) {
        this.properties = properties;
        this.authService = authService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (isBlank(properties.email()) || isBlank(properties.password())) {
            return;
        }
        if (authService.emailExists(properties.email())) {
            return;
        }
        String name = isBlank(properties.fullName()) ? "TaskBridge Admin" : properties.fullName();
        authService.registerAdmin(properties.email(), properties.password(), name);
        log.info("Created bootstrap admin account {}", properties.email());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @ConfigurationProperties("taskbridge.admin")
    record AdminProperties(String email, String password, String fullName) {
    }
}
