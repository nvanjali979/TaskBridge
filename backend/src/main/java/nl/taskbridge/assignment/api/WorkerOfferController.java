package nl.taskbridge.assignment.api;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import nl.taskbridge.assignment.application.WorkerOfferService;
import nl.taskbridge.assignment.application.WorkerOfferService.WorkerOfferView;
import nl.taskbridge.shared.security.CurrentUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/worker/offers")
@PreAuthorize("hasRole('WORKER')")
@Tag(name = "Worker offers")
class WorkerOfferController {

    private final WorkerOfferService offers;

    WorkerOfferController(WorkerOfferService offers) {
        this.offers = offers;
    }

    @GetMapping
    @Operation(summary = "Jobs offered to me, newest first, with the match score")
    List<WorkerOfferView> myOffers(@AuthenticationPrincipal Jwt jwt) {
        return offers.forWorker(CurrentUser.id(jwt));
    }
}
