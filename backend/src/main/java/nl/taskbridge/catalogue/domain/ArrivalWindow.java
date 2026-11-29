package nl.taskbridge.catalogue.domain;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * A two-hour window, in Dutch local time, in which the professional arrives.
 * Customers choose one of the fixed {@link #START_TIMES}.
 */
public record ArrivalWindow(LocalDate date, LocalTime start) {

    public static final ZoneId ZONE = ZoneId.of("Europe/Amsterdam");
    public static final Duration LENGTH = Duration.ofHours(2);
    public static final List<LocalTime> START_TIMES = List.of(
            LocalTime.of(8, 0), LocalTime.of(10, 0), LocalTime.of(12, 0),
            LocalTime.of(14, 0), LocalTime.of(16, 0), LocalTime.of(18, 0));

    /** Windows starting at or after this time are charged the out-of-hours rate. */
    private static final LocalTime OUT_OF_HOURS_FROM = LocalTime.of(18, 0);

    public ArrivalWindow {
        if (date == null || start == null) {
            throw new IllegalArgumentException("date and start are required");
        }
        if (!START_TIMES.contains(start)) {
            throw new IllegalArgumentException("Unsupported arrival window start: " + start);
        }
    }

    public static boolean isSupportedStart(LocalTime start) {
        return START_TIMES.contains(start);
    }

    public Instant startInstant() {
        return ZonedDateTime.of(date, start, ZONE).toInstant();
    }

    public Instant endInstant() {
        return ZonedDateTime.of(date, start.plus(LENGTH), ZONE).toInstant();
    }

    public boolean isWeekend() {
        DayOfWeek day = date.getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }

    public boolean isOutOfHours() {
        return !start.isBefore(OUT_OF_HOURS_FROM);
    }
}
