package nl.taskbridge.booking.domain;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** The requested status change is not allowed from the booking's current status. Rendered as 409. */
public class IllegalBookingTransitionException extends ErrorResponseException {

    private final BookingStatus from;
    private final BookingStatus to;

    public IllegalBookingTransitionException(BookingStatus from, BookingStatus to) {
        super(HttpStatus.CONFLICT, problem(from, to), null);
        this.from = from;
        this.to = to;
    }

    private static ProblemDetail problem(BookingStatus from, BookingStatus to) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "A booking that is " + from + " cannot be changed to " + to + ".");
        problem.setTitle("Booking status conflict");
        problem.setType(URI.create("urn:taskbridge:problem:booking-status-conflict"));
        problem.setProperty("currentStatus", from);
        return problem;
    }

    public BookingStatus getFrom() {
        return from;
    }

    public BookingStatus getTo() {
        return to;
    }
}
