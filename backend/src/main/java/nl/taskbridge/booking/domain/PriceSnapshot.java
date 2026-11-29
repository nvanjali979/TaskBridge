package nl.taskbridge.booking.domain;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import nl.taskbridge.catalogue.domain.PriceEstimate;

/** The price estimate shown to the customer when they booked, in EUR. */
@Embeddable
public class PriceSnapshot {

    @Column(name = "price_net", nullable = false)
    private BigDecimal net;

    @Column(name = "price_vat", nullable = false)
    private BigDecimal vat;

    @Column(name = "price_total", nullable = false)
    private BigDecimal total;

    @Column(name = "price_low", nullable = false)
    private BigDecimal low;

    @Column(name = "price_high", nullable = false)
    private BigDecimal high;

    protected PriceSnapshot() {
        // for JPA
    }

    public static PriceSnapshot of(PriceEstimate estimate) {
        PriceSnapshot p = new PriceSnapshot();
        p.net = estimate.net();
        p.vat = estimate.vat();
        p.total = estimate.total();
        p.low = estimate.low();
        p.high = estimate.high();
        return p;
    }

    public BigDecimal getNet() {
        return net;
    }

    public BigDecimal getVat() {
        return vat;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public BigDecimal getLow() {
        return low;
    }

    public BigDecimal getHigh() {
        return high;
    }
}
