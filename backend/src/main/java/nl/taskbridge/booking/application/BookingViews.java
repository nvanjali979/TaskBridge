package nl.taskbridge.booking.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

import nl.taskbridge.booking.domain.Booking;
import nl.taskbridge.booking.domain.BookingStatus;
import nl.taskbridge.booking.domain.PriceSnapshot;
import nl.taskbridge.booking.domain.ServiceAddress;
import nl.taskbridge.booking.domain.StatusChange;
import nl.taskbridge.catalogue.domain.ArrivalWindow;
import nl.taskbridge.catalogue.domain.Urgency;
import nl.taskbridge.identity.application.UserDirectory.Contact;

/** Read models returned by the booking API. Built inside a transaction so no lazy loading leaks out. */
public final class BookingViews {

    private BookingViews() {
    }

    public record BookingView(
            UUID id,
            String reference,
            ServiceRef service,
            String description,
            Urgency urgency,
            BookingStatus status,
            boolean cancellable,
            WindowView arrivalWindow,
            int estimatedDurationMinutes,
            AddressView address,
            PriceView price,
            /** The assigned professional, once they have accepted; otherwise null. */
            ProfessionalView professional,
            Instant createdAt,
            List<StatusChangeView> history) {
    }

    public record ServiceRef(String code, String name) {
    }

    public record ProfessionalView(String name, String phone) {
    }

    /** Statuses in which the customer may see who is coming. */
    static boolean showsProfessional(BookingStatus status) {
        return status == BookingStatus.CONFIRMED || status == BookingStatus.IN_PROGRESS
                || status == BookingStatus.COMPLETED;
    }

    /** Both the exact instants and the Dutch local date/times, so clients need no time-zone maths. */
    public record WindowView(Instant start, Instant end, LocalDate date, LocalTime startTime, LocalTime endTime) {
        static WindowView of(Instant start, Instant end) {
            ZonedDateTime localStart = start.atZone(ArrivalWindow.ZONE);
            ZonedDateTime localEnd = end.atZone(ArrivalWindow.ZONE);
            return new WindowView(start, end, localStart.toLocalDate(), localStart.toLocalTime(),
                    localEnd.toLocalTime());
        }
    }

    public record AddressView(String postcode, int houseNumber, String addition, String street, String city) {
        static AddressView of(ServiceAddress a) {
            return new AddressView(a.getPostcode(), a.getHouseNumber(), a.getAddition(), a.getStreet(), a.getCity());
        }
    }

    public record PriceView(String currency, BigDecimal net, BigDecimal vat, BigDecimal total, BigDecimal low,
            BigDecimal high) {
        static PriceView of(PriceSnapshot p) {
            return new PriceView("EUR", p.getNet(), p.getVat(), p.getTotal(), p.getLow(), p.getHigh());
        }
    }

    public record StatusChangeView(BookingStatus from, BookingStatus to, String reason, Instant at) {
        static StatusChangeView of(StatusChange c) {
            return new StatusChangeView(c.getFromStatus(), c.getToStatus(), c.getReason(), c.getOccurredAt());
        }
    }

    static BookingView of(Booking b, String serviceName, Contact professional, boolean includeHistory) {
        ProfessionalView professionalView = professional != null && showsProfessional(b.getStatus())
                ? new ProfessionalView(professional.fullName(), professional.phone())
                : null;
        return new BookingView(
                b.getId(),
                b.getReference(),
                new ServiceRef(b.getServiceCode(), serviceName),
                b.getDescription(),
                b.getUrgency(),
                b.getStatus(),
                b.getStatus().isCancellableByCustomer(),
                WindowView.of(b.getArrivalWindowStart(), b.getArrivalWindowEnd()),
                b.getEstimatedDurationMinutes(),
                AddressView.of(b.getAddress()),
                PriceView.of(b.getPrice()),
                professionalView,
                b.getCreatedAt(),
                includeHistory ? b.getHistory().stream().map(StatusChangeView::of).toList() : List.of());
    }
}
