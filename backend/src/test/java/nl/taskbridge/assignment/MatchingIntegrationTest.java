package nl.taskbridge.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;
import nl.taskbridge.TestcontainersConfiguration;
import nl.taskbridge.assignment.application.WaitingBookingMatcher;
import nl.taskbridge.assignment.infrastructure.ReservationStore;
import nl.taskbridge.shared.geo.GeocodingPort;
import nl.taskbridge.support.TestGeocoder;
import nl.taskbridge.support.TestUsers;
import nl.taskbridge.support.TestUsers.TestUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * End-to-end matching: real API, real PostgreSQL (with the exclusion constraint), mocked geocoder.
 * Every test starts with all existing workers suspended, so only the workers it creates can match.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class MatchingIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ReservationStore reservations;

    @Autowired
    WaitingBookingMatcher waitingMatcher;

    @MockitoBean
    GeocodingPort geocoder;

    String customer;

    @BeforeEach
    void setUp() throws Exception {
        TestGeocoder.stub(geocoder);
        jdbc.sql("UPDATE worker_profiles SET status = 'SUSPENDED' WHERE status = 'ACTIVE'").update();
        customer = TestUsers.registerCustomer(mvc);
    }

    @Test
    void offersTheJobToTheBestMatchAndHoldsTheirTime() throws Exception {
        TestUser nearExpert = worker("EXPERT", TestGeocoder.JORDAAN, 20, 4);
        TestUser farJunior = worker("JUNIOR", TestGeocoder.UTRECHT, 50, 4);

        String booking = book(customer, futureDate(), "10:00");

        assertThat(bookingStatus(booking)).isEqualTo("OFFERED");
        assertThat(JsonPath.<List<String>>read(bookingJson(booking), "$.history[*].to"))
                .containsExactly("REQUESTED", "MATCHING", "OFFERED");

        String offers = TestUsers.workerOffers(mvc, nearExpert);
        assertThat(JsonPath.<Integer>read(offers, "$.length()")).isEqualTo(1);
        assertThat(JsonPath.<String>read(offers, "$[0].status")).isEqualTo("OFFERED");
        assertThat(JsonPath.<String>read(offers, "$[0].job.bookingId")).isEqualTo(booking);
        assertThat(JsonPath.<String>read(offers, "$[0].job.area")).isEqualTo("1012 Amsterdam");
        assertThat(JsonPath.<Double>read(offers, "$[0].distanceKm")).isBetween(0.5, 2.0);
        assertThat(JsonPath.<Double>read(offers, "$[0].score.skill")).isEqualTo(100.0);
        assertThat(reservations.statusForBooking(UUID.fromString(booking), nearExpert.id())).isEqualTo("HELD");

        assertThat(JsonPath.<Integer>read(TestUsers.workerOffers(mvc, farJunior), "$.length()")).isZero();
    }

    @Test
    void closerWorkerWinsBetweenEqualProfessionals() throws Exception {
        TestUser east = worker("SKILLED", TestGeocoder.EAST, 20, 4);
        TestUser jordaan = worker("SKILLED", TestGeocoder.JORDAAN, 20, 4);

        book(customer, futureDate(), "10:00");

        assertThat(JsonPath.<Integer>read(TestUsers.workerOffers(mvc, jordaan), "$.length()")).isEqualTo(1);
        assertThat(JsonPath.<Integer>read(TestUsers.workerOffers(mvc, east), "$.length()")).isZero();
    }

    @Test
    void bookingIsUnassignedWhenNobodyIsInRange() throws Exception {
        worker("EXPERT", TestGeocoder.UTRECHT, 10, 4); // 35 km away, travels at most 10 km

        String booking = book(customer, futureDate(), "10:00");

        assertThat(bookingStatus(booking)).isEqualTo("UNASSIGNED");
    }

    @Test
    void ignoresWorkersWithoutTheSkillOrNotWorkingThen() throws Exception {
        TestUsers.registerWorkerWithProfile(mvc, "ELECTRICAL", "EXPERT", TestGeocoder.JORDAAN, 20, 4, "07:00", "21:00");
        TestUsers.registerWorkerWithProfile(mvc, "PLUMBING", "EXPERT", TestGeocoder.JORDAAN, 20, 4, "13:00", "21:00");

        String booking = book(customer, futureDate(), "10:00");

        assertThat(bookingStatus(booking)).isEqualTo("UNASSIGNED");
    }

    @Test
    void neverOffersOverlappingJobsToTheSameWorker() throws Exception {
        TestUser onlyWorker = worker("EXPERT", TestGeocoder.JORDAAN, 20, 4);
        String otherCustomer = TestUsers.registerCustomer(mvc);
        LocalDate date = futureDate();

        String first = book(customer, date, "10:00");
        String second = book(otherCustomer, date, "12:00"); // 10:00 job runs until ~14:00 incl. travel buffer

        assertThat(bookingStatus(first)).isEqualTo("OFFERED");
        assertThat(bookingStatus(second)).isEqualTo("UNASSIGNED");
        assertThat(JsonPath.<Integer>read(TestUsers.workerOffers(mvc, onlyWorker), "$.length()")).isEqualTo(1);
    }

    @Test
    void respectsTheWorkersDailyJobLimit() throws Exception {
        worker("EXPERT", TestGeocoder.JORDAAN, 20, 1);
        LocalDate date = futureDate();

        String morning = book(customer, date, "08:00");
        String afternoon = book(customer, date, "16:00"); // no overlap, but the worker takes 1 job a day

        assertThat(bookingStatus(morning)).isEqualTo("OFFERED");
        assertThat(bookingStatus(afternoon)).isEqualTo("UNASSIGNED");
    }

    @Test
    void picksUpBookingsThatWereNeverMatched() throws Exception {
        // A booking made while nobody was available ends UNASSIGNED; pretend instead that it was created
        // while matching was switched off: still REQUESTED, created a minute ago.
        String booking = book(customer, futureDate(), "10:00");
        jdbc.sql("UPDATE bookings SET status = 'REQUESTED', created_at = now() - interval '1 minute' WHERE id = :id")
                .param("id", UUID.fromString(booking)).update();
        TestUser worker = worker("EXPERT", TestGeocoder.JORDAAN, 20, 4);

        assertThat(waitingMatcher.matchWaiting()).isGreaterThanOrEqualTo(1);

        assertThat(bookingStatus(booking)).isEqualTo("OFFERED");
        assertThat(JsonPath.<Integer>read(TestUsers.workerOffers(mvc, worker), "$.length()")).isEqualTo(1);
    }

    @Test
    void resumesBookingsStuckInMatching() throws Exception {
        String booking = book(customer, futureDate(), "10:00"); // no workers yet: UNASSIGNED
        jdbc.sql("UPDATE bookings SET status = 'MATCHING', updated_at = now() - interval '1 minute' WHERE id = :id")
                .param("id", UUID.fromString(booking)).update();
        worker("EXPERT", TestGeocoder.JORDAAN, 20, 4);

        waitingMatcher.matchWaiting();

        assertThat(bookingStatus(booking)).isEqualTo("OFFERED");
    }

    @Test
    void leavesBrandNewBookingsToTheirOwnMatching() throws Exception {
        String booking = book(customer, futureDate(), "10:00"); // no workers: UNASSIGNED straight away
        jdbc.sql("UPDATE bookings SET status = 'REQUESTED' WHERE id = :id")
                .param("id", UUID.fromString(booking)).update();

        waitingMatcher.matchWaiting();

        assertThat(bookingStatus(booking)).isEqualTo("REQUESTED"); // inside the grace period
    }

    @Test
    void databaseRejectsOverlappingReservationsUnderConcurrency() throws Exception {
        TestUser worker = worker("EXPERT", TestGeocoder.UTRECHT, 1, 4); // out of range: no offers interfere
        UUID booking = UUID.fromString(book(customer, futureDate(), "10:00"));
        Instant start = Instant.now().plus(10, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);

        int threads = 8;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Instant myStart = start.plus(i * 10L, ChronoUnit.MINUTES); // all overlap each other
            Callable<Boolean> attempt = () -> {
                ready.countDown();
                go.await();
                try {
                    reservations.hold(worker.id(), booking, myStart, myStart.plus(3, ChronoUnit.HOURS), Instant.now());
                    return true;
                } catch (DataIntegrityViolationException | PessimisticLockingFailureException e) {
                    // Rejected by the exclusion constraint, or aborted by PostgreSQL to break a deadlock
                    // between concurrent overlapping inserts. Either way, nothing was reserved.
                    return false;
                }
            };
            results.add(pool.submit(attempt));
        }
        ready.await();
        go.countDown();

        int succeeded = 0;
        for (Future<Boolean> result : results) {
            succeeded += result.get() ? 1 : 0;
        }
        pool.shutdown();
        assertThat(succeeded).isEqualTo(1);
    }

    // ---- helpers ----

    private TestUser worker(String level, String postcode, int maxTravelKm, int maxDailyJobs) throws Exception {
        return TestUsers.registerWorkerWithProfile(mvc, "PLUMBING", level, postcode, maxTravelKm, maxDailyJobs,
                "07:00", "21:00");
    }

    private String book(String customerAuth, LocalDate date, String window) throws Exception {
        String body = mvc.perform(post("/api/bookings")
                        .header("Authorization", customerAuth)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceCode":"PLUMBING","description":"The kitchen tap is leaking.","urgency":"STANDARD",
                                 "date":"%s","windowStart":"%s","address":{"postcode":"1012 RJ","houseNumber":147}}
                                """.formatted(date, window)))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String bookingJson(String bookingId) throws Exception {
        return mvc.perform(get("/api/bookings/" + bookingId).header("Authorization", customer))
                .andReturn().getResponse().getContentAsString();
    }

    private String bookingStatus(String bookingId) throws Exception {
        String json = mvc.perform(get("/api/bookings/" + bookingId).header("Authorization", customer))
                .andReturn().getResponse().getContentAsString();
        if (json.isEmpty() || json.contains("\"Booking not found\"")) {
            // Booked by another customer in this test: read the status directly.
            return jdbc.sql("SELECT status FROM bookings WHERE id = :id").param("id", UUID.fromString(bookingId))
                    .query(String.class).single();
        }
        return JsonPath.read(json, "$.status");
    }

    private static LocalDate futureDate() {
        return LocalDate.now(ZoneId.of("Europe/Amsterdam")).plusDays(3);
    }
}
