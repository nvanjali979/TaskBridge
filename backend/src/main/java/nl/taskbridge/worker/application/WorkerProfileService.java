package nl.taskbridge.worker.application;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import nl.taskbridge.catalogue.application.CatalogueService;
import nl.taskbridge.catalogue.domain.ServiceCategory;
import nl.taskbridge.identity.domain.WorkerRegistered;
import nl.taskbridge.shared.error.InvalidRequestException;
import nl.taskbridge.shared.geo.AddressLookupService;
import nl.taskbridge.shared.geo.GeocodedAddress;
import nl.taskbridge.worker.domain.ExperienceLevel;
import nl.taskbridge.worker.domain.WorkerProfile;
import nl.taskbridge.worker.domain.WorkerSkill;
import nl.taskbridge.worker.domain.WorkingHours;
import nl.taskbridge.worker.infrastructure.WorkerProfileRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WorkerProfileService {

    private final WorkerProfileRepository profiles;
    private final CatalogueService catalogue;
    private final AddressLookupService addresses;
    private final Clock clock;

    /**
     * Whether new workers must be approved by an admin before they receive job offers.
     * Off for now (taskbridge.workers.require-verification); switch on once admin verification exists.
     */
    private final boolean requireVerification;

    WorkerProfileService(WorkerProfileRepository profiles, CatalogueService catalogue, AddressLookupService addresses,
            Clock clock, @Value("${taskbridge.workers.require-verification:false}") boolean requireVerification) {
        this.profiles = profiles;
        this.catalogue = catalogue;
        this.addresses = addresses;
        this.clock = clock;
        this.requireVerification = requireVerification;
    }

    /** Runs inside the registration transaction: if this fails, the account is not created either. */
    @EventListener
    @Transactional
    public void on(WorkerRegistered event) {
        profiles.save(WorkerProfile.register(event.userId(), requireVerification, clock.instant()));
    }

    @Transactional(readOnly = true)
    public Optional<WorkerProfile> find(UUID workerId) {
        return profiles.findById(workerId);
    }

    @Transactional(readOnly = true)
    public Optional<WorkerProfileView> view(UUID workerId) {
        return profiles.findById(workerId).map(WorkerProfileView::of);
    }

    public record SkillInput(String serviceCode, ExperienceLevel experienceLevel, String certificationRef) {
    }

    public record HoursInput(int dayOfWeek, LocalTime start, LocalTime end) {
    }

    public record UpdateProfileCommand(String postcode, int houseNumber, String addition, int maxTravelKm,
            int maxDailyJobs, List<SkillInput> skills, List<HoursInput> workingHours) {
    }

    @Transactional
    public WorkerProfileView update(UUID workerId, UpdateProfileCommand command) {
        WorkerProfile profile = profiles.findById(workerId)
                .orElseThrow(() -> new InvalidRequestException("worker", "No worker profile exists for this account"));
        List<WorkerSkill> skills = validateSkills(command.skills());
        List<WorkingHours> hours = validateHours(command.workingHours());
        GeocodedAddress base = addresses.verify(command.postcode(), command.houseNumber(), command.addition());

        profile.update(base, command.maxTravelKm(), command.maxDailyJobs(), skills, hours, clock.instant());
        profiles.saveAndFlush(profile);
        return WorkerProfileView.of(profile);
    }

    private List<WorkerSkill> validateSkills(List<SkillInput> input) {
        Map<String, ServiceCategory> services = catalogue.activeServices().stream()
                .collect(Collectors.toMap(ServiceCategory::getCode, Function.identity()));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < input.size(); i++) {
            SkillInput skill = input.get(i);
            ServiceCategory service = services.get(skill.serviceCode());
            if (service == null) {
                throw new InvalidRequestException("skills[" + i + "].serviceCode", "is not an available service");
            }
            if (!seen.add(skill.serviceCode())) {
                throw new InvalidRequestException("skills[" + i + "].serviceCode", "is listed more than once");
            }
            boolean needsCertification = service.getRequiredCertification() != null;
            if (needsCertification && (skill.certificationRef() == null || skill.certificationRef().isBlank())) {
                throw new InvalidRequestException("skills[" + i + "].certificationRef",
                        service.getName() + " requires a certification number");
            }
        }
        return input.stream()
                .map(s -> new WorkerSkill(s.serviceCode(), s.experienceLevel(), s.certificationRef()))
                .toList();
    }

    private static List<WorkingHours> validateHours(List<HoursInput> input) {
        Set<Integer> days = new HashSet<>();
        for (int i = 0; i < input.size(); i++) {
            HoursInput hours = input.get(i);
            if (hours.dayOfWeek() < 1 || hours.dayOfWeek() > 7) {
                throw new InvalidRequestException("workingHours[" + i + "].dayOfWeek", "must be 1 (Monday) to 7 (Sunday)");
            }
            if (!days.add(hours.dayOfWeek())) {
                throw new InvalidRequestException("workingHours[" + i + "].dayOfWeek", "is listed more than once");
            }
            if (!hours.end().isAfter(hours.start())) {
                throw new InvalidRequestException("workingHours[" + i + "].end", "must be after the start time");
            }
        }
        return input.stream()
                .map(h -> new WorkingHours(DayOfWeek.of(h.dayOfWeek()), h.start(), h.end()))
                .toList();
    }
}
