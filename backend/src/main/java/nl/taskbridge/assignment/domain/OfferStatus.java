package nl.taskbridge.assignment.domain;

public enum OfferStatus {
    /** Waiting for the worker to respond. */
    OFFERED,
    ACCEPTED,
    DECLINED,
    /** The worker did not respond in time. */
    EXPIRED,
    /** Taken back by the platform, e.g. because the customer cancelled. */
    WITHDRAWN
}
