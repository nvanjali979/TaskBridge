package nl.taskbridge.booking.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import nl.taskbridge.catalogue.domain.ArrivalWindow;
import nl.taskbridge.catalogue.domain.Urgency;

/** A customer's service request and its lifecycle. */
@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private String reference;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "service_code", nullable = false, updatable = false)
    private String serviceCode;

    @Column(nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Urgency urgency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(name = "arrival_window_start", nullable = false)
    private Instant arrivalWindowStart;

    @Column(name = "arrival_window_end", nullable = false)
    private Instant arrivalWindowEnd;

    @Column(name = "estimated_duration_min", nullable = false)
    private int estimatedDurationMinutes;

    @Embedded
    private ServiceAddress address;

    @Embedded
    private PriceSnapshot price;

    @Column(name = "assigned_worker_id")
    private UUID assignedWorkerId;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("occurredAt ASC, id ASC")
    private List<StatusChange> history = new ArrayList<>();

    protected Booking() {
        // for JPA
    }

    /** Creates a new booking in status {@link BookingStatus#REQUESTED}. */
    public static Booking request(String reference, UUID customerId, String serviceCode, String description,
            Urgency urgency, ArrivalWindow window, int estimatedDurationMinutes, ServiceAddress address,
            PriceSnapshot price, String idempotencyKey, Instant now) {
        Booking b = new Booking();
        b.id = UUID.randomUUID();
        b.reference = reference;
        b.customerId = customerId;
        b.serviceCode = serviceCode;
        b.description = description.trim();
        b.urgency = urgency;
        b.arrivalWindowStart = window.startInstant();
        b.arrivalWindowEnd = window.endInstant();
        b.estimatedDurationMinutes = estimatedDurationMinutes;
        b.address = address;
        b.price = price;
        b.idempotencyKey = idempotencyKey;
        b.createdAt = now;
        b.updatedAt = now;
        b.status = BookingStatus.REQUESTED;
        b.history.add(new StatusChange(b, null, BookingStatus.REQUESTED, customerId, null, now));
        return b;
    }

    /**
     * Moves the booking to {@code next} and records the change.
     *
     * @throws IllegalBookingTransitionException if the state machine does not allow it
     */
    public void transitionTo(BookingStatus next, UUID actorId, String reason, Instant now) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalBookingTransitionException(status, next);
        }
        history.add(new StatusChange(this, status, next, actorId, reason, now));
        status = next;
        updatedAt = now;
    }

    public void cancelByCustomer(UUID customerId, String reason, Instant now) {
        transitionTo(BookingStatus.CANCELLED, customerId, reason, now);
    }

    /** The worker accepted the offer: they are now assigned to the job. */
    public void confirmWith(UUID workerId, Instant now) {
        transitionTo(BookingStatus.CONFIRMED, workerId, null, now);
        this.assignedWorkerId = workerId;
    }

    public void startWork(UUID workerId, Instant now) {
        requireAssigned(workerId);
        transitionTo(BookingStatus.IN_PROGRESS, workerId, null, now);
    }

    public void completeWork(UUID workerId, Instant now) {
        requireAssigned(workerId);
        transitionTo(BookingStatus.COMPLETED, workerId, null, now);
    }

    public boolean isOwnedBy(UUID userId) {
        return customerId.equals(userId);
    }

    public boolean isAssignedTo(UUID workerId) {
        return workerId != null && workerId.equals(assignedWorkerId);
    }

    private void requireAssigned(UUID workerId) {
        if (!isAssignedTo(workerId)) {
            throw new IllegalStateException("Booking " + id + " is not assigned to worker " + workerId);
        }
    }

    public UUID getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getServiceCode() {
        return serviceCode;
    }

    public String getDescription() {
        return description;
    }

    public Urgency getUrgency() {
        return urgency;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public Instant getArrivalWindowStart() {
        return arrivalWindowStart;
    }

    public Instant getArrivalWindowEnd() {
        return arrivalWindowEnd;
    }

    public int getEstimatedDurationMinutes() {
        return estimatedDurationMinutes;
    }

    public ServiceAddress getAddress() {
        return address;
    }

    public PriceSnapshot getPrice() {
        return price;
    }

    public UUID getAssignedWorkerId() {
        return assignedWorkerId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<StatusChange> getHistory() {
        return Collections.unmodifiableList(history);
    }
}
