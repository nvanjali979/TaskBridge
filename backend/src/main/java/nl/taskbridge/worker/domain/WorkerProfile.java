package nl.taskbridge.worker.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import nl.taskbridge.shared.geo.GeocodedAddress;

/**
 * A worker's professional profile. Shares its id with the worker's user account.
 * A worker receives job offers only once the profile is {@link #isComplete() complete} and ACTIVE.
 */
@Entity
@Table(name = "worker_profiles")
public class WorkerProfile {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WorkerStatus status;

    @Column(name = "base_postcode")
    private String basePostcode;

    @Column(name = "base_house_number")
    private Integer baseHouseNumber;

    @Column(name = "base_addition")
    private String baseAddition;

    @Column(name = "base_street")
    private String baseStreet;

    @Column(name = "base_city")
    private String baseCity;

    @Column(name = "base_latitude")
    private Double baseLatitude;

    @Column(name = "base_longitude")
    private Double baseLongitude;

    @Column(name = "max_travel_km", nullable = false)
    private int maxTravelKm = 15;

    @Column(name = "max_daily_jobs", nullable = false)
    private int maxDailyJobs = 4;

    @Column(name = "rating_sum", nullable = false)
    private long ratingSum;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount;

    @ElementCollection
    @CollectionTable(name = "worker_skills", joinColumns = @JoinColumn(name = "worker_id"))
    @OrderBy("serviceCode")
    private List<WorkerSkill> skills = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "working_hours", joinColumns = @JoinColumn(name = "worker_id"))
    @OrderBy("dayOfWeek")
    private List<WorkingHours> workingHours = new ArrayList<>();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Version
    private Long version;

    protected WorkerProfile() {
        // for JPA
    }

    /**
     * A new worker's profile: {@link WorkerStatus#PENDING_VERIFICATION} until an admin approves it,
     * or {@link WorkerStatus#ACTIVE} straight away when verification is switched off.
     */
    public static WorkerProfile register(UUID userId, boolean requireVerification, Instant now) {
        WorkerProfile profile = new WorkerProfile();
        profile.userId = userId;
        profile.status = requireVerification ? WorkerStatus.PENDING_VERIFICATION : WorkerStatus.ACTIVE;
        profile.createdAt = now;
        return profile;
    }

    /** Replaces everything the worker manages themselves in one go. */
    public void update(GeocodedAddress base, int maxTravelKm, int maxDailyJobs, Collection<WorkerSkill> skills,
            Collection<WorkingHours> workingHours, Instant now) {
        this.basePostcode = base.postcode();
        this.baseHouseNumber = base.houseNumber();
        this.baseAddition = base.addition();
        this.baseStreet = base.street();
        this.baseCity = base.city();
        this.baseLatitude = base.latitude();
        this.baseLongitude = base.longitude();
        this.maxTravelKm = maxTravelKm;
        this.maxDailyJobs = maxDailyJobs;
        this.skills.clear();
        this.skills.addAll(skills);
        this.workingHours.clear();
        this.workingHours.addAll(workingHours);
        this.updatedAt = now;
    }

    /** Has everything matching needs: a base location, at least one skill and at least one working day. */
    public boolean isComplete() {
        return baseLatitude != null && !skills.isEmpty() && !workingHours.isEmpty();
    }

    public UUID getUserId() {
        return userId;
    }

    public WorkerStatus getStatus() {
        return status;
    }

    public String getBasePostcode() {
        return basePostcode;
    }

    public Integer getBaseHouseNumber() {
        return baseHouseNumber;
    }

    public String getBaseAddition() {
        return baseAddition;
    }

    public String getBaseStreet() {
        return baseStreet;
    }

    public String getBaseCity() {
        return baseCity;
    }

    public Double getBaseLatitude() {
        return baseLatitude;
    }

    public Double getBaseLongitude() {
        return baseLongitude;
    }

    public int getMaxTravelKm() {
        return maxTravelKm;
    }

    public int getMaxDailyJobs() {
        return maxDailyJobs;
    }

    public long getRatingSum() {
        return ratingSum;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public List<WorkerSkill> getSkills() {
        return Collections.unmodifiableList(skills);
    }

    public List<WorkingHours> getWorkingHours() {
        return Collections.unmodifiableList(workingHours);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
