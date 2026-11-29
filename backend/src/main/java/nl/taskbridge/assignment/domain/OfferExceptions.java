package nl.taskbridge.assignment.domain;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Errors when a worker responds to an offer, rendered as problem details. */
public final class OfferExceptions {

    private OfferExceptions() {
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail, String type) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create("urn:taskbridge:problem:" + type));
        return problem;
    }

    /** No such offer for this worker. Another worker's offers are reported the same way. */
    public static class OfferNotFound extends ErrorResponseException {
        public OfferNotFound() {
            super(HttpStatus.NOT_FOUND, problem(HttpStatus.NOT_FOUND, "Offer not found",
                    "This job offer does not exist.", "offer-not-found"), null);
        }
    }

    /** The offer was already accepted, declined, expired or withdrawn. */
    public static class OfferNotOpen extends ErrorResponseException {
        public OfferNotOpen(OfferStatus current) {
            super(HttpStatus.CONFLICT, withStatus(problem(HttpStatus.CONFLICT, "Offer no longer open",
                    "This job offer is " + current.name().toLowerCase() + " and can no longer be changed.",
                    "offer-not-open"), current), null);
        }
    }

    /** The response time has passed; the offer is about to move to the next professional. */
    public static class OfferExpired extends ErrorResponseException {
        public OfferExpired() {
            super(HttpStatus.CONFLICT, withStatus(problem(HttpStatus.CONFLICT, "Offer expired",
                    "The time to respond to this job offer has passed.", "offer-expired"), OfferStatus.EXPIRED),
                    null);
        }
    }

    private static ProblemDetail withStatus(ProblemDetail problem, OfferStatus status) {
        problem.setProperty("offerStatus", status);
        return problem;
    }
}
