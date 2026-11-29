package nl.taskbridge.shared.geo;

/** A verified Dutch address with its WGS84 coordinates. */
public record GeocodedAddress(
        String postcode,
        int houseNumber,
        String addition,
        String street,
        String city,
        double latitude,
        double longitude) {

    public String displayName() {
        String number = addition == null ? String.valueOf(houseNumber) : houseNumber + "-" + addition;
        return street + " " + number + ", " + postcode.substring(0, 4) + " " + postcode.substring(4) + " " + city;
    }
}
