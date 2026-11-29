package nl.taskbridge.catalogue.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A bookable service with its pricing rules. Rates are net amounts in EUR, excluding BTW. */
@Entity
@Table(name = "service_categories")
public class ServiceCategory {

    @Id
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String description;

    @Column(name = "callout_fee", nullable = false)
    private BigDecimal calloutFee;

    @Column(name = "hourly_rate", nullable = false)
    private BigDecimal hourlyRate;

    @Column(name = "default_duration_min", nullable = false)
    private int defaultDurationMinutes;

    @Column(name = "urgency_multiplier", nullable = false)
    private BigDecimal urgencyMultiplier;

    @Column(name = "out_of_hours_multiplier", nullable = false)
    private BigDecimal outOfHoursMultiplier;

    @Column(name = "weekend_multiplier", nullable = false)
    private BigDecimal weekendMultiplier;

    @Column(name = "vat_rate", nullable = false)
    private BigDecimal vatRate;

    @Column(name = "required_certification")
    private String requiredCertification;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean active;

    protected ServiceCategory() {
        // for JPA
    }

    /** For tests and seeding. */
    public ServiceCategory(String code, String name, BigDecimal calloutFee, BigDecimal hourlyRate,
            int defaultDurationMinutes, BigDecimal urgencyMultiplier, BigDecimal outOfHoursMultiplier,
            BigDecimal weekendMultiplier, BigDecimal vatRate) {
        this.code = code;
        this.name = name;
        this.description = name;
        this.calloutFee = calloutFee;
        this.hourlyRate = hourlyRate;
        this.defaultDurationMinutes = defaultDurationMinutes;
        this.urgencyMultiplier = urgencyMultiplier;
        this.outOfHoursMultiplier = outOfHoursMultiplier;
        this.weekendMultiplier = weekendMultiplier;
        this.vatRate = vatRate;
        this.active = true;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getCalloutFee() {
        return calloutFee;
    }

    public BigDecimal getHourlyRate() {
        return hourlyRate;
    }

    public int getDefaultDurationMinutes() {
        return defaultDurationMinutes;
    }

    public BigDecimal getUrgencyMultiplier() {
        return urgencyMultiplier;
    }

    public BigDecimal getOutOfHoursMultiplier() {
        return outOfHoursMultiplier;
    }

    public BigDecimal getWeekendMultiplier() {
        return weekendMultiplier;
    }

    public BigDecimal getVatRate() {
        return vatRate;
    }

    public String getRequiredCertification() {
        return requiredCertification;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public boolean isActive() {
        return active;
    }
}
