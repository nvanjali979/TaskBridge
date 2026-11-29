package nl.taskbridge.shared.geo;

import nl.taskbridge.shared.error.InvalidRequestException;
import org.springframework.stereotype.Service;

/** Validates user-entered Dutch addresses and resolves them to verified addresses with coordinates. */
@Service
public class AddressLookupService {

    private final GeocodingPort geocoder;

    AddressLookupService(GeocodingPort geocoder) {
        this.geocoder = geocoder;
    }

    /**
     * @throws InvalidRequestException if the postcode is malformed or the address does not exist
     * @throws GeocodingUnavailableException if the lookup service is down
     */
    public GeocodedAddress verify(String postcode, int houseNumber, String addition) {
        if (!DutchAddressQuery.isValidPostcode(postcode)) {
            throw new InvalidRequestException("postcode", "must be a Dutch postcode, e.g. 1012 AB");
        }
        if (houseNumber < 1) {
            throw new InvalidRequestException("houseNumber", "must be a positive number");
        }
        return geocoder.lookup(new DutchAddressQuery(postcode, houseNumber, addition))
                .orElseThrow(() -> new InvalidRequestException("houseNumber",
                        "We could not find this address. Check the postcode, house number and addition."));
    }
}
