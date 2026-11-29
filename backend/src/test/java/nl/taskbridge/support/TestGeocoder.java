package nl.taskbridge.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;

import nl.taskbridge.shared.geo.DutchAddressQuery;
import nl.taskbridge.shared.geo.GeocodedAddress;
import nl.taskbridge.shared.geo.GeocodingPort;

/** Fixed test addresses with real-world coordinates, so distances are realistic. */
public final class TestGeocoder {

    /** Customer address: Dam square, Amsterdam. */
    public static final String DAM = "1012RJ";
    /** About 1 km west of the Dam (Jordaan). */
    public static final String JORDAAN = "1016AA";
    /** About 3.5 km east of the Dam (Watergraafsmeer). */
    public static final String EAST = "1097AA";
    /** Utrecht, about 35 km from the Dam. */
    public static final String UTRECHT = "3511AB";

    private record Place(String street, String city, double lat, double lon) {
    }

    private static final Map<String, Place> PLACES = Map.of(
            DAM, new Place("Nieuwezijds Voorburgwal", "Amsterdam", 52.37316, 4.89090),
            JORDAAN, new Place("Prinsengracht", "Amsterdam", 52.37450, 4.87650),
            EAST, new Place("Middenweg", "Amsterdam", 52.35650, 4.93800),
            UTRECHT, new Place("Oudegracht", "Utrecht", 52.09200, 5.12000));

    private TestGeocoder() {
    }

    /** Makes the mock resolve the known postcodes (any house number) and nothing else. */
    public static void stub(GeocodingPort geocoder) {
        when(geocoder.lookup(any())).thenAnswer(call -> {
            DutchAddressQuery q = call.getArgument(0);
            Place place = PLACES.get(q.postcode());
            return place == null ? Optional.empty()
                    : Optional.of(new GeocodedAddress(q.postcode(), q.houseNumber(), q.addition(), place.street(),
                            place.city(), place.lat(), place.lon()));
        });
    }
}
