package nl.taskbridge.shared.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Background jobs (e.g. expiring unanswered offers). Switched off in tests, which run the jobs
 * explicitly so results are deterministic.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "taskbridge.scheduling.enabled", havingValue = "true", matchIfMissing = true)
class SchedulingConfig {
}
