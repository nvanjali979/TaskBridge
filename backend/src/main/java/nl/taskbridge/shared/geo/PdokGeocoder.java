package nl.taskbridge.shared.geo;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Geocoder backed by PDOK Locatieserver, the Dutch government's free address service
 * (based on the BAG address register). No API key required.
 */
@Component
class PdokGeocoder implements GeocodingPort {

    private static final Logger log = LoggerFactory.getLogger(PdokGeocoder.class);
    private static final Pattern POINT = Pattern.compile("POINT\\(([-0-9.]+) ([-0-9.]+)\\)");
    private static final String FIELDS =
            "straatnaam,huisnummer,huisletter,huisnummertoevoeging,postcode,woonplaatsnaam,centroide_ll";

    private final RestClient client;

    @Autowired
    PdokGeocoder(@Value("${taskbridge.geocoding.pdok-url:https://api.pdok.nl/bzk/locatieserver/search/v3_1}")
            String baseUrl) {
        this(RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory()));
    }

    /** For tests: lets a mock server be bound to the builder. */
    PdokGeocoder(RestClient.Builder builder) {
        this.client = builder.build();
    }

    @Override
    public Optional<GeocodedAddress> lookup(DutchAddressQuery query) {
        PdokResponse response;
        try {
            response = client.get()
                    .uri(uri -> uri.path("/free")
                            .queryParam("q", "postcode:{postcode} and huisnummer:{number}")
                            .queryParam("fq", "type:adres")
                            .queryParam("fl", FIELDS)
                            .queryParam("rows", 20)
                            .build(query.postcode(), query.houseNumber()))
                    .retrieve()
                    .body(PdokResponse.class);
        } catch (RestClientException e) {
            log.warn("PDOK address lookup failed: {}", e.getMessage());
            throw new GeocodingUnavailableException(e);
        }
        if (response == null || response.response() == null || response.response().docs() == null) {
            return Optional.empty();
        }
        return response.response().docs().stream()
                .filter(doc -> query.postcode().equals(doc.postcode()) && doc.huisnummer() == query.houseNumber())
                .filter(doc -> Objects.equals(query.addition(), doc.addition()))
                .min(Comparator.comparing(Doc::straatnaam))
                .flatMap(doc -> toAddress(doc, query));
    }

    private static Optional<GeocodedAddress> toAddress(Doc doc, DutchAddressQuery query) {
        Matcher point = doc.centroide_ll() == null ? null : POINT.matcher(doc.centroide_ll());
        if (point == null || !point.matches()) {
            return Optional.empty();
        }
        double longitude = Double.parseDouble(point.group(1));
        double latitude = Double.parseDouble(point.group(2));
        return Optional.of(new GeocodedAddress(doc.postcode(), doc.huisnummer(), query.addition(),
                doc.straatnaam(), doc.woonplaatsnaam(), latitude, longitude));
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(5));
        return factory;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PdokResponse(Body response) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Body(List<Doc> docs) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Doc(String straatnaam, int huisnummer, String huisletter, String huisnummertoevoeging, String postcode,
            String woonplaatsnaam, String centroide_ll) {

        /** BAG splits additions into a letter (12A) and a suffix (12-1, 12A-bis); combine both. */
        String addition() {
            String letter = huisletter == null ? "" : huisletter;
            String suffix = huisnummertoevoeging == null ? "" : huisnummertoevoeging;
            String combined = letter.isEmpty() || suffix.isEmpty() ? letter + suffix : letter + "-" + suffix;
            return combined.isEmpty() ? null : combined.toUpperCase(Locale.ROOT);
        }
    }
}
