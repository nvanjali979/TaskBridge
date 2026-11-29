package nl.taskbridge.catalogue.application;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import nl.taskbridge.catalogue.domain.ArrivalWindow;
import nl.taskbridge.catalogue.domain.PriceCalculator;
import nl.taskbridge.catalogue.domain.PriceEstimate;
import nl.taskbridge.catalogue.domain.ServiceCategory;
import nl.taskbridge.catalogue.domain.Urgency;
import nl.taskbridge.catalogue.infrastructure.ServiceCategoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

/** Public API of the catalogue module. */
@Service
public class CatalogueService {

    private final ServiceCategoryRepository categories;

    CatalogueService(ServiceCategoryRepository categories) {
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    public List<ServiceCategory> activeServices() {
        return categories.findByActiveTrueOrderBySortOrder();
    }

    /** An active service, or 404 if it does not exist or is no longer offered. */
    @Transactional(readOnly = true)
    public ServiceCategory activeService(String code) {
        return categories.findById(code)
                .filter(ServiceCategory::isActive)
                .orElseThrow(() -> new ServiceNotFound(code));
    }

    /** Whether workers need a certification to do this service (e.g. boiler work). */
    @Transactional(readOnly = true)
    public boolean requiresCertification(String code) {
        return categories.findById(code).map(c -> c.getRequiredCertification() != null).orElse(false);
    }

    /** Display names of all services, including inactive ones (past bookings may refer to them). */
    @Transactional(readOnly = true)
    public Map<String, String> serviceNames() {
        return categories.findAll().stream()
                .collect(Collectors.toMap(ServiceCategory::getCode, ServiceCategory::getName));
    }

    @Transactional(readOnly = true)
    public PriceEstimate estimate(String serviceCode, Urgency urgency, ArrivalWindow window) {
        return PriceCalculator.estimate(activeService(serviceCode), urgency, window);
    }

    public static class ServiceNotFound extends ErrorResponseException {
        public ServiceNotFound(String code) {
            super(HttpStatus.NOT_FOUND, problem(code), null);
        }

        private static ProblemDetail problem(String code) {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                    "Service '" + code + "' is not available.");
            problem.setTitle("Service not found");
            problem.setType(URI.create("urn:taskbridge:problem:service-not-found"));
            return problem;
        }
    }
}
