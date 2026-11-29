package nl.taskbridge.worker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** A service the worker offers, at a given experience level. */
@Embeddable
public class WorkerSkill {

    @Column(name = "service_code", nullable = false)
    private String serviceCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "experience_level", nullable = false)
    private ExperienceLevel experienceLevel;

    /** Registration number of a required certification, e.g. for boiler work. */
    @Column(name = "certification_ref")
    private String certificationRef;

    protected WorkerSkill() {
        // for JPA
    }

    public WorkerSkill(String serviceCode, ExperienceLevel experienceLevel, String certificationRef) {
        this.serviceCode = serviceCode;
        this.experienceLevel = experienceLevel;
        this.certificationRef = certificationRef == null || certificationRef.isBlank() ? null : certificationRef.trim();
    }

    public String getServiceCode() {
        return serviceCode;
    }

    public ExperienceLevel getExperienceLevel() {
        return experienceLevel;
    }

    public String getCertificationRef() {
        return certificationRef;
    }
}
