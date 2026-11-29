package nl.taskbridge.worker.application;

import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

import nl.taskbridge.worker.domain.ExperienceLevel;
import nl.taskbridge.worker.domain.WorkerProfile;
import nl.taskbridge.worker.domain.WorkerStatus;

/** What a worker sees and edits on their profile page. */
public record WorkerProfileView(
        WorkerStatus status,
        boolean complete,
        BaseAddress baseAddress,
        int maxTravelKm,
        int maxDailyJobs,
        List<Skill> skills,
        List<Hours> workingHours) {

    public record BaseAddress(String postcode, int houseNumber, String addition, String street, String city) {
    }

    public record Skill(String serviceCode, ExperienceLevel experienceLevel, String certificationRef) {
    }

    public record Hours(int dayOfWeek, LocalTime start, LocalTime end) {
    }

    static WorkerProfileView of(WorkerProfile p) {
        BaseAddress base = p.getBaseLatitude() == null ? null
                : new BaseAddress(p.getBasePostcode(), p.getBaseHouseNumber(), p.getBaseAddition(), p.getBaseStreet(),
                        p.getBaseCity());
        return new WorkerProfileView(
                p.getStatus(),
                p.isComplete(),
                base,
                p.getMaxTravelKm(),
                p.getMaxDailyJobs(),
                p.getSkills().stream()
                        .map(s -> new Skill(s.getServiceCode(), s.getExperienceLevel(), s.getCertificationRef()))
                        .sorted(Comparator.comparing(Skill::serviceCode))
                        .toList(),
                p.getWorkingHours().stream()
                        .map(h -> new Hours(h.getDay().getValue(), h.getStartTime(), h.getEndTime()))
                        .sorted(Comparator.comparingInt(Hours::dayOfWeek))
                        .toList());
    }
}
