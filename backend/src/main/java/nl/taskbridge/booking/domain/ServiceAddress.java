package nl.taskbridge.booking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import nl.taskbridge.shared.geo.GeocodedAddress;

/** Snapshot of the job address, copied onto the booking when it is created. */
@Embeddable
public class ServiceAddress {

    @Column(nullable = false)
    private String postcode;

    @Column(name = "house_number", nullable = false)
    private int houseNumber;

    @Column(name = "house_number_addition")
    private String addition;

    @Column(nullable = false)
    private String street;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    protected ServiceAddress() {
        // for JPA
    }

    public static ServiceAddress of(GeocodedAddress address) {
        ServiceAddress a = new ServiceAddress();
        a.postcode = address.postcode();
        a.houseNumber = address.houseNumber();
        a.addition = address.addition();
        a.street = address.street();
        a.city = address.city();
        a.latitude = address.latitude();
        a.longitude = address.longitude();
        return a;
    }

    public String getPostcode() {
        return postcode;
    }

    public int getHouseNumber() {
        return houseNumber;
    }

    public String getAddition() {
        return addition;
    }

    public String getStreet() {
        return street;
    }

    public String getCity() {
        return city;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }
}
