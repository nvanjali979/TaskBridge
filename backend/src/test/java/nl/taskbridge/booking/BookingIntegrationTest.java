package nl.taskbridge.booking;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import nl.taskbridge.TestcontainersConfiguration;
import nl.taskbridge.shared.geo.DutchAddressQuery;
import nl.taskbridge.shared.geo.GeocodedAddress;
import nl.taskbridge.shared.geo.GeocodingPort;
import nl.taskbridge.support.TestUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class BookingIntegrationTest {

    private static final GeocodedAddress DAM = new GeocodedAddress("1012RJ", 147, null,
            "Nieuwezijds Voorburgwal", "Amsterdam", 52.37316398, 4.89089949);

    @Autowired
    MockMvc mvc;

    @MockitoBean
    GeocodingPort geocoder;

    String customer;

    @BeforeEach
    void setUp() throws Exception {
        when(geocoder.lookup(any())).thenAnswer(call -> {
            DutchAddressQuery q = call.getArgument(0);
            return q.postcode().equals("1012RJ") && q.houseNumber() == 147 ? Optional.of(DAM) : Optional.empty();
        });
        customer = TestUsers.registerCustomer(mvc);
    }

    @Test
    void createsBookingWithServerSideAddressAndPrice() throws Exception {
        createBooking(customer, newKey(), validBooking())
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("/api/bookings/")))
                .andExpect(jsonPath("$.reference", startsWith("TB-")))
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.cancellable").value(true))
                .andExpect(jsonPath("$.service.name").value("Plumbing"))
                .andExpect(jsonPath("$.address.street").value("Nieuwezijds Voorburgwal"))
                .andExpect(jsonPath("$.address.city").value("Amsterdam"))
                .andExpect(jsonPath("$.arrivalWindow.startTime").value("10:00:00"))
                .andExpect(jsonPath("$.arrivalWindow.endTime").value("12:00:00"))
                .andExpect(jsonPath("$.estimatedDurationMinutes").value(90))
                .andExpect(jsonPath("$.price.currency").value("EUR"))
                .andExpect(jsonPath("$.price.total").isNumber())
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andExpect(jsonPath("$.history[0].to").value("REQUESTED"));
    }

    @Test
    void retryWithSameIdempotencyKeyReturnsOriginalBooking() throws Exception {
        String key = newKey();
        String first = createBooking(customer, key, validBooking())
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        createBooking(customer, key, validBooking())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((String) JsonPath.read(first, "$.id")));

        mvc.perform(get("/api/bookings").header("Authorization", customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void differentKeysCreateSeparateBookings() throws Exception {
        createBooking(customer, newKey(), validBooking()).andExpect(status().isCreated());
        createBooking(customer, newKey(), validBooking()).andExpect(status().isCreated());

        mvc.perform(get("/api/bookings").header("Authorization", customer))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void idempotencyKeyIsRequired() throws Exception {
        mvc.perform(post("/api/bookings")
                        .header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBooking()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsAddressThatDoesNotExist() throws Exception {
        createBooking(customer, newKey(), booking("PLUMBING", "STANDARD", futureDate(), "10:00", "9999ZZ", 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.houseNumber").exists());
    }

    @Test
    void rejectsMalformedPostcode() throws Exception {
        createBooking(customer, newKey(), booking("PLUMBING", "STANDARD", futureDate(), "10:00", "ABC123", 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.postcode").exists());
    }

    @Test
    void standardJobsNeedTwelveHoursNotice() throws Exception {
        // 08:00 today (Dutch time) is always less than 12 hours away, or already past.
        createBooking(customer, newKey(), booking("PLUMBING", "STANDARD", today(), "08:00", "1012RJ", 147))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.windowStart").exists());
    }

    @Test
    void rejectsDatesTooFarAhead() throws Exception {
        createBooking(customer, newKey(), booking("PLUMBING", "STANDARD", today().plusDays(90), "10:00", "1012RJ", 147))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.date").exists());
    }

    @Test
    void rejectsShortDescription() throws Exception {
        String body = validBooking().replace("The kitchen tap is leaking under the sink.", "Leak");
        createBooking(customer, newKey(), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.description").exists());
    }

    @Test
    void unknownServiceIsNotFound() throws Exception {
        createBooking(customer, newKey(), booking("ROOFING", "STANDARD", futureDate(), "10:00", "1012RJ", 147))
                .andExpect(status().isNotFound());
    }

    @Test
    void customersCannotSeeEachOthersBookings() throws Exception {
        String body = createBooking(customer, newKey(), validBooking()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");
        String otherCustomer = TestUsers.registerCustomer(mvc);

        mvc.perform(get("/api/bookings/" + id).header("Authorization", otherCustomer))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/bookings/" + id + "/cancel").header("Authorization", otherCustomer))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyCustomersCanBook() throws Exception {
        createBooking(TestUsers.registerWorker(mvc), newKey(), validBooking()).andExpect(status().isForbidden());
        mvc.perform(post("/api/bookings").header("Idempotency-Key", newKey())
                        .contentType(MediaType.APPLICATION_JSON).content(validBooking()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cancelsBookingOnceAndRecordsHistory() throws Exception {
        String body = createBooking(customer, newKey(), validBooking()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");

        mvc.perform(post("/api/bookings/" + id + "/cancel")
                        .header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Fixed it myself\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellable").value(false))
                .andExpect(jsonPath("$.history", hasSize(4)))
                .andExpect(jsonPath("$.history[3].reason").value("Fixed it myself"));

        mvc.perform(post("/api/bookings/" + id + "/cancel").header("Authorization", customer))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.currentStatus").value("CANCELLED"));
    }

    private ResultActions createBooking(String token, String key, String body) throws Exception {
        return mvc.perform(post("/api/bookings")
                .header("Authorization", token)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static String validBooking() {
        return booking("PLUMBING", "STANDARD", futureDate(), "10:00", "1012 RJ", 147);
    }

    private static String booking(String service, String urgency, LocalDate date, String window, String postcode,
            int houseNumber) {
        return """
                {"serviceCode":"%s","description":"The kitchen tap is leaking under the sink.","urgency":"%s",
                 "date":"%s","windowStart":"%s","address":{"postcode":"%s","houseNumber":%d}}
                """.formatted(service, urgency, date, window, postcode, houseNumber);
    }

    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("Europe/Amsterdam"));
    }

    private static LocalDate futureDate() {
        return today().plusDays(3);
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }
}
