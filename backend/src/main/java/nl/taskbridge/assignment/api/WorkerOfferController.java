package nl.taskbridge.assignment.api;

import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import nl.taskbridge.assignment.application.OfferResponseService;
import nl.taskbridge.assignment.application.WorkerOfferService;
import nl.taskbridge.assignment.application.WorkerOfferService.WorkerOfferView;
import nl.taskbridge.shared.security.CurrentUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/worker/offers")
@PreAuthorize("hasRole('WORKER')")
@Tag(name = "Worker offers")
class WorkerOfferController {

    private final WorkerOfferService offers;
    private final OfferResponseService responses;

    WorkerOfferController(WorkerOfferService offers, OfferResponseService responses) {
        this.offers = offers;
        this.responses = responses;
    }

    @GetMapping
    @Operation(summary = "Jobs offered to me, newest first, with the match score")
    List<WorkerOfferView> myOffers(@AuthenticationPrincipal Jwt jwt) {
        return offers.forWorker(CurrentUser.id(jwt));
    }

    @PostMapping("/{offerId}/accept")
    @Operation(summary = "Accept a job offer; the booking is confirmed with me")
    WorkerOfferView accept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID offerId) {
        UUID workerId = CurrentUser.id(jwt);
        responses.accept(offerId, workerId);
        return offers.one(offerId, workerId);
    }

    @PostMapping("/{offerId}/decline")
    @Operation(summary = "Decline a job offer; it goes to the next professional")
    WorkerOfferView decline(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID offerId) {
        UUID workerId = CurrentUser.id(jwt);
        responses.decline(offerId, workerId);
        return offers.one(offerId, workerId);
    }
}
