package nl.taskbridge.shared.geo;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class GeocodingUnavailableException extends ErrorResponseException {

    public GeocodingUnavailableException(Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, problem(), cause);
    }

    private static ProblemDetail problem() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "We cannot check addresses right now. Please try again in a few minutes.");
        problem.setTitle("Address lookup unavailable");
        problem.setType(URI.create("urn:taskbridge:problem:geocoding-unavailable"));
        return problem;
    }
}
