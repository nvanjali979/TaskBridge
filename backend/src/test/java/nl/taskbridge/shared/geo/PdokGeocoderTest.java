package nl.taskbridge.shared.geo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PdokGeocoderTest {

    private MockRestServiceServer server;
    private PdokGeocoder geocoder;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://pdok.test");
        server = MockRestServiceServer.bindTo(builder).build();
        geocoder = new PdokGeocoder(builder);
    }

    @Test
    void parsesAddressAndCoordinates() {
        server.expect(requestTo(startsWith("https://pdok.test/free")))
                .andExpect(queryParam("q", "postcode:1012RJ%20and%20huisnummer:147"))
                .andRespond(withSuccess("""
                        {"response":{"numFound":1,"docs":[{
                          "woonplaatsnaam":"Amsterdam","postcode":"1012RJ","huisnummer":147,
                          "straatnaam":"Nieuwezijds Voorburgwal","centroide_ll":"POINT(4.89089949 52.37316398)"}]}}
                        """, MediaType.APPLICATION_JSON));

        Optional<GeocodedAddress> result = geocoder.lookup(new DutchAddressQuery("1012 rj", 147, null));

        assertThat(result).hasValueSatisfying(a -> {
            assertThat(a.street()).isEqualTo("Nieuwezijds Voorburgwal");
            assertThat(a.city()).isEqualTo("Amsterdam");
            assertThat(a.latitude()).isEqualTo(52.37316398);
            assertThat(a.longitude()).isEqualTo(4.89089949);
            assertThat(a.displayName()).isEqualTo("Nieuwezijds Voorburgwal 147, 1012 RJ Amsterdam");
        });
    }

    @Test
    void matchesTheRequestedAddition() {
        server.expect(requestTo(startsWith("https://pdok.test/free")))
                .andRespond(withSuccess("""
                        {"response":{"docs":[
                          {"woonplaatsnaam":"Utrecht","postcode":"3511AB","huisnummer":12,
                           "straatnaam":"Oudegracht","centroide_ll":"POINT(5.1 52.1)"},
                          {"woonplaatsnaam":"Utrecht","postcode":"3511AB","huisnummer":12,"huisletter":"a",
                           "straatnaam":"Oudegracht","centroide_ll":"POINT(5.2 52.2)"}]}}
                        """, MediaType.APPLICATION_JSON));

        Optional<GeocodedAddress> result = geocoder.lookup(new DutchAddressQuery("3511AB", 12, "a"));

        assertThat(result).hasValueSatisfying(a -> {
            assertThat(a.addition()).isEqualTo("A");
            assertThat(a.longitude()).isEqualTo(5.2);
        });
    }

    @Test
    void doesNotGuessAnAdditionThatDoesNotExist() {
        server.expect(requestTo(startsWith("https://pdok.test/free")))
                .andRespond(withSuccess("""
                        {"response":{"docs":[{"woonplaatsnaam":"Utrecht","postcode":"3511AB","huisnummer":12,
                          "straatnaam":"Oudegracht","centroide_ll":"POINT(5.1 52.1)"}]}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(geocoder.lookup(new DutchAddressQuery("3511AB", 12, "Z"))).isEmpty();
    }

    @Test
    void returnsEmptyWhenNotFound() {
        server.expect(requestTo(startsWith("https://pdok.test/free")))
                .andRespond(withSuccess("{\"response\":{\"numFound\":0,\"docs\":[]}}", MediaType.APPLICATION_JSON));

        assertThat(geocoder.lookup(new DutchAddressQuery("9999ZZ", 1, null))).isEmpty();
    }

    @Test
    void reportsOutagesAsUnavailable() {
        server.expect(requestTo(startsWith("https://pdok.test/free"))).andRespond(withServerError());

        assertThatThrownBy(() -> geocoder.lookup(new DutchAddressQuery("1012RJ", 147, null)))
                .isInstanceOf(GeocodingUnavailableException.class);
    }
}
