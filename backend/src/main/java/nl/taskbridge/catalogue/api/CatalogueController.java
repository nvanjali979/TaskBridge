package nl.taskbridge.catalogue.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import nl.taskbridge.catalogue.application.CatalogueService;
import nl.taskbridge.catalogue.domain.ArrivalWindow;
import nl.taskbridge.catalogue.domain.PriceCalculator;
import nl.taskbridge.catalogue.domain.PriceEstimate;
import nl.taskbridge.catalogue.domain.ServiceCategory;
import nl.taskbridge.catalogue.domain.Urgency;
import nl.taskbridge.shared.error.InvalidRequestException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Services and pricing")
class CatalogueController {

    private final CatalogueService catalogue;

    CatalogueController(CatalogueService catalogue) {
        this.catalogue = catalogue;
    }

    @GetMapping("/services")
    @SecurityRequirements
    @Operation(summary = "All bookable services with their starting price")
    List<ServiceResponse> services() {
        return catalogue.activeServices().stream().map(ServiceResponse::from).toList();
    }

    @GetMapping("/services/{code}")
    @SecurityRequirements
    @Operation(summary = "One bookable service")
    ServiceResponse service(@PathVariable String code) {
        return ServiceResponse.from(catalogue.activeService(code));
    }

    @GetMapping("/arrival-windows")
    @SecurityRequirements
    @Operation(summary = "The arrival windows customers can choose from (Europe/Amsterdam time)")
    List<WindowResponse> arrivalWindows() {
        return ArrivalWindow.START_TIMES.stream()
                .map(start -> new WindowResponse(start, start.plus(ArrivalWindow.LENGTH),
                        new ArrivalWindow(LocalDate.of(2000, 1, 3), start).isOutOfHours()))
                .toList();
    }

    @PostMapping("/pricing/estimate")
    @SecurityRequirements
    @Operation(summary = "Estimate the price of a job")
    PriceEstimate estimate(@Valid @RequestBody EstimateRequest request) {
        ArrivalWindow window = null;
        if (request.date() != null || request.windowStart() != null) {
            if (request.date() == null) {
                throw new InvalidRequestException("date", "is required when windowStart is given");
            }
            if (request.windowStart() == null || !ArrivalWindow.isSupportedStart(request.windowStart())) {
                throw new InvalidRequestException("windowStart", "must be one of the available arrival windows");
            }
            window = new ArrivalWindow(request.date(), request.windowStart());
        }
        return catalogue.estimate(request.serviceCode(), request.urgency(), window);
    }

    record ServiceResponse(String code, String name, String description, int defaultDurationMinutes,
            BigDecimal fromPrice, String requiredCertification) {
        static ServiceResponse from(ServiceCategory s) {
            return new ServiceResponse(s.getCode(), s.getName(), s.getDescription(), s.getDefaultDurationMinutes(),
                    PriceCalculator.fromPrice(s), s.getRequiredCertification());
        }
    }

    record WindowResponse(LocalTime start, LocalTime end, boolean outOfHours) {
    }

    record EstimateRequest(@NotBlank String serviceCode, @NotNull Urgency urgency, LocalDate date,
            LocalTime windowStart) {
    }
}
