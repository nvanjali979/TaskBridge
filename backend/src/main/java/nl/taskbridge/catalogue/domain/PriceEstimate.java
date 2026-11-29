package nl.taskbridge.catalogue.domain;

import java.math.BigDecimal;
import java.util.List;

/**
 * An estimated price in EUR. {@code total} includes BTW; {@code low}/{@code high} give the range
 * shown to customers because the actual time on site can vary.
 */
public record PriceEstimate(
        BigDecimal calloutFee,
        BigDecimal labour,
        List<Surcharge> surcharges,
        BigDecimal net,
        BigDecimal vatRate,
        BigDecimal vat,
        BigDecimal total,
        BigDecimal low,
        BigDecimal high,
        int durationMinutes) {

    public record Surcharge(String type, BigDecimal multiplier) {
    }
}
