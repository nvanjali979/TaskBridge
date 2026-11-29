package nl.taskbridge.catalogue.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Calculates price estimates:
 *
 * <pre>
 * net   = (callout fee + hourly rate x hours) x urgency multiplier x max(out-of-hours, weekend multiplier)
 * total = net + BTW
 * range = total -15% .. +15%, rounded down/up to whole euros
 * </pre>
 *
 * Pure and stateless so it can be unit tested and reused by the booking module.
 */
public final class PriceCalculator {

    static final BigDecimal RANGE = new BigDecimal("0.15");
    private static final BigDecimal MINUTES_PER_HOUR = BigDecimal.valueOf(60);

    private PriceCalculator() {
    }

    public static PriceEstimate estimate(ServiceCategory service, Urgency urgency, ArrivalWindow window) {
        int minutes = service.getDefaultDurationMinutes();
        BigDecimal hours = BigDecimal.valueOf(minutes).divide(MINUTES_PER_HOUR, 4, RoundingMode.HALF_UP);
        BigDecimal labour = money(service.getHourlyRate().multiply(hours));
        BigDecimal base = service.getCalloutFee().add(labour);

        List<PriceEstimate.Surcharge> surcharges = new ArrayList<>();
        BigDecimal multiplier = BigDecimal.ONE;
        if (urgency == Urgency.URGENT) {
            multiplier = multiplier.multiply(service.getUrgencyMultiplier());
            surcharges.add(new PriceEstimate.Surcharge("URGENT", service.getUrgencyMultiplier()));
        }
        if (window != null) {
            BigDecimal timing = BigDecimal.ONE;
            String timingType = null;
            if (window.isOutOfHours() && service.getOutOfHoursMultiplier().compareTo(timing) > 0) {
                timing = service.getOutOfHoursMultiplier();
                timingType = "OUT_OF_HOURS";
            }
            if (window.isWeekend() && service.getWeekendMultiplier().compareTo(timing) > 0) {
                timing = service.getWeekendMultiplier();
                timingType = "WEEKEND";
            }
            if (timingType != null) {
                multiplier = multiplier.multiply(timing);
                surcharges.add(new PriceEstimate.Surcharge(timingType, timing));
            }
        }

        BigDecimal net = money(base.multiply(multiplier));
        BigDecimal vat = money(net.multiply(service.getVatRate()));
        BigDecimal total = net.add(vat);
        BigDecimal low = total.multiply(BigDecimal.ONE.subtract(RANGE)).setScale(0, RoundingMode.FLOOR).setScale(2);
        BigDecimal high = total.multiply(BigDecimal.ONE.add(RANGE)).setScale(0, RoundingMode.CEILING).setScale(2);

        return new PriceEstimate(service.getCalloutFee().setScale(2, RoundingMode.HALF_UP), labour,
                List.copyOf(surcharges), net, service.getVatRate(), vat, total, low, high, minutes);
    }

    /** The lowest standard price (weekday, normal hours, not urgent), shown as "from" price. */
    public static BigDecimal fromPrice(ServiceCategory service) {
        return estimate(service, Urgency.STANDARD, null).low();
    }

    private static BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
