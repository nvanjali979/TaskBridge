package nl.taskbridge.identity.domain;

import java.util.UUID;

/**
 * Published when a worker account is created. Handled synchronously, inside the registration
 * transaction, by the worker module so the account and its profile are created atomically.
 */
public record WorkerRegistered(UUID userId) {
}
