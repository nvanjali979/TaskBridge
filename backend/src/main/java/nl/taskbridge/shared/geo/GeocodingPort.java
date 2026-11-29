package nl.taskbridge.shared.geo;

import java.util.Optional;

/** Resolves a Dutch postcode and house number to a verified address with coordinates. */
public interface GeocodingPort {

    /**
     * @return the address, or empty if it does not exist
     * @throws GeocodingUnavailableException if the lookup service cannot be reached
     */
    Optional<GeocodedAddress> lookup(DutchAddressQuery query);
}
