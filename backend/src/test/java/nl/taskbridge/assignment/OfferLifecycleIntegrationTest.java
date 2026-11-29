package nl.taskbridge.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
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
import nl.taskbridge.assignment.application.OfferExpirySweeper;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Accept, decline, expiry, withdrawal and the job's day-of steps, through the real API and database.
 * Every test starts with all existing workers suspended, so only the workers it creates can match.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class OfferLifecycleIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    ReservationStore reservations;

    @Autowired
    OfferExpirySweeper sweeper;

    @MockitoBean
    GeocodingPort geocoder;

    String customer;

    @BeforeEach
    void setUp() throws Exception {
        TestGeocoder.stub(geocoder);
        jdbc.sql("UPDATE worker_profiles SET status = 'SUSPENDED' WHERE status = 'ACTIVE'").update();
        sweeper.sweep(); // clear overdue offers left by other tests
        customer = TestUsers.registerCustomer(mvc);
    }

    @Test
    void acceptingConfirmsTheBookingAndSharesContactDetails() throws Exception {
        TestUser worker = worker(TestGeocoder.JORDAAN);
        String booking = book();
        String offer = openOfferId(worker);

        // Before accepting, the worker sees only the area.
        mvc.perform(get("/api/worker/offers").header("Authorization", worker.auth()))
                .andExpect(jsonPath("$[0].job.address").value(nullValue()))
                .andExpect(jsonPath("$[0].job.customerName").value(nullValue()));

        respond(worker, offer, "accept")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.job.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.job.address").value("Nieuwezijds Voorburgwal 147, 1012 RJ Amsterdam"))
                .andExpect(jsonPath("$.job.customerName").value("Test User"));

        mvc.perform(get("/api/bookings/" + booking).header("Authorization", customer))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.professional.name").value("Test User"))
                .andExpect(jsonPath("$.professional.phone").value("+31 6 12345678"));
        assertThat(reservationStatus(booking, worker)).isEqualTo("CONFIRMED");
    }

    @Test
    void decliningMovesTheJobToTheNextBestWorker() throws Exception {
        TestUser near = worker(TestGeocoder.JORDAAN);
        TestUser further = worker(TestGeocoder.EAST);
        String booking = book();

        respond(near, openOfferId(near), "decline")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"));

        assertThat(bookingStatus(booking)).isEqualTo("OFFERED");
        assertThat(openOfferId(further)).isNotNull();
        assertThat(reservationStatus(booking, near)).isEqualTo("RELEASED");
        assertThat(reservationStatus(booking, further)).isEqualTo("HELD");
        assertThat(JsonPath.<List<String>>read(bookingJson(booking), "$.history[*].to"))
                .containsExactly("REQUESTED", "MATCHING", "OFFERED", "MATCHING", "OFFERED");
    }

    @Test
    void decliningWithNobodyLeftMarksTheBookingUnassigned() throws Exception {
        TestUser only = worker(TestGeocoder.JORDAAN);
        String booking = book();

        respond(only, openOfferId(only), "decline").andExpect(status().isOk());

        assertThat(bookingStatus(booking)).isEqualTo("UNASSIGNED");
    }

    @Test
    void unansweredOffersExpireAndMoveOn() throws Exception {
        TestUser slow = worker(TestGeocoder.JORDAAN);
        TestUser next = worker(TestGeocoder.EAST);
        String booking = book();
        String offer = openOfferId(slow);
        makeDue(offer);

        assertThat(sweeper.sweep()).isEqualTo(1);

        assertThat(offerStatus(offer)).isEqualTo("EXPIRED");
        assertThat(reservationStatus(booking, slow)).isEqualTo("RELEASED");
        assertThat(openOfferId(next)).isNotNull();
        assertThat(bookingStatus(booking)).isEqualTo("OFFERED");
        assertThat(sweeper.sweep()).isZero();
    }

    @Test
    void acceptingAfterTheResponseTimeIsRejected() throws Exception {
        TestUser worker = worker(TestGeocoder.JORDAAN);
        book();
        String offer = openOfferId(worker);
        makeDue(offer);

        respond(worker, offer, "accept")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.offerStatus").value("EXPIRED"));
    }

    @Test
    void anOfferCanBeAnsweredOnlyOnceAndOnlyByItsWorker() throws Exception {
        TestUser worker = worker(TestGeocoder.JORDAAN);
        TestUser stranger = TestUsers.registerWorkerUser(mvc);
        book();
        String offer = openOfferId(worker);

        respond(stranger, offer, "accept").andExpect(status().isNotFound());
        respond(worker, offer, "accept").andExpect(status().isOk());
        respond(worker, offer, "accept")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.offerStatus").value("ACCEPTED"));
        respond(worker, offer, "decline").andExpect(status().isConflict());
    }

    @Test
    void cancellingWithdrawsTheOpenOfferAndReleasesTheTime() throws Exception {
        TestUser worker = worker(TestGeocoder.JORDAAN);
        String booking = book();
        String offer = openOfferId(worker);

        cancel(booking).andExpect(status().isOk());

        assertThat(offerStatus(offer)).isEqualTo("WITHDRAWN");
        assertThat(reservationStatus(booking, worker)).isEqualTo("RELEASED");
        respond(worker, offer, "accept")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.offerStatus").value("WITHDRAWN"));
    }

    @Test
    void cancellingAConfirmedJobFreesTheWorkersTime() throws Exception {
        TestUser worker = worker(TestGeocoder.JORDAAN);
        String booking = book();
        respond(worker, openOfferId(worker), "accept").andExpect(status().isOk());

        cancel(booking).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(reservationStatus(booking, worker)).isEqualTo("RELEASED");
    }

    @Test
    void theAssignedWorkerStartsAndCompletesTheJob() throws Exception {
        TestUser worker = worker(TestGeocoder.JORDAAN);
        TestUser other = TestUsers.registerWorkerUser(mvc);
        String booking = book();
        respond(worker, openOfferId(worker), "accept").andExpect(status().isOk());

        job(other, booking, "start").andExpect(status().isNotFound());
        job(worker, booking, "complete").andExpect(status().isConflict()); // not started yet
        job(worker, booking, "start").andExpect(status().isNoContent());
        assertThat(bookingStatus(booking)).isEqualTo("IN_PROGRESS");
        cancel(booking).andExpect(status().isConflict()); // work has started
        job(worker, booking, "complete").andExpect(status().isNoContent());

        mvc.perform(get("/api/bookings/" + booking).header("Authorization", customer))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.professional.name").value("Test User"));
    }

    @Test
    void stopsAfterTheMaximumNumberOfOffers() throws Exception {
        List<TestUser> workers = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            workers.add(worker(TestGeocoder.JORDAAN));
        }
        String booking = book();

        for (int attempt = 1; attempt <= 5; attempt++) {
            TestUser offered = workers.stream().filter(this::hasOpenOffer).findFirst().orElseThrow();
            respond(offered, openOfferId(offered), "decline").andExpect(status().isOk());
        }

        assertThat(bookingStatus(booking)).isEqualTo("UNASSIGNED"); // the 6th worker is never asked
        assertThat(jdbc.sql("SELECT count(*) FROM assignment_offers WHERE booking_id = :id")
                .param("id", UUID.fromString(booking)).query(Integer.class).single()).isEqualTo(5);
    }

    @Test
    void simultaneousAcceptAndCancelLeaveAConsistentState() throws Exception {
        for (int round = 0; round < 5; round++) {
            jdbc.sql("UPDATE worker_profiles SET status = 'SUSPENDED' WHERE status = 'ACTIVE'").update();
            TestUser worker = worker(TestGeocoder.JORDAAN);
            String booking = book();
            String offer = openOfferId(worker);

            CountDownLatch go = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            Callable<Integer> accept = () -> {
                go.await();
                return respond(worker, offer, "accept").andReturn().getResponse().getStatus();
            };
            Callable<Integer> cancelIt = () -> {
                go.await();
                return cancel(booking).andReturn().getResponse().getStatus();
            };
            Future<Integer> accepted = pool.submit(accept);
            Future<Integer> cancelled = pool.submit(cancelIt);
            go.countDown();
            int acceptStatus = accepted.get();
            int cancelStatus = cancelled.get();
            pool.shutdown();

            String bookingStatus = bookingStatus(booking);
            String offerStatus = offerStatus(offer);
            String reservation = reservationStatus(booking, worker);
            if (bookingStatus.equals("CONFIRMED")) {
                // Accept won; the cancellation must have been rejected.
                assertThat(acceptStatus).isEqualTo(200);
                assertThat(cancelStatus).isEqualTo(409);
                assertThat(offerStatus).isEqualTo("ACCEPTED");
                assertThat(reservation).isEqualTo("CONFIRMED");
            } else {
                // Cancel won (possibly after the accept): no time may stay blocked.
                assertThat(bookingStatus).isEqualTo("CANCELLED");
                assertThat(cancelStatus).isEqualTo(200);
                assertThat(offerStatus).isIn("WITHDRAWN", "ACCEPTED");
                assertThat(reservation).isEqualTo("RELEASED");
            }
        }
    }

    // ---- helpers ----

    private TestUser worker(String postcode) throws Exception {
        return TestUsers.registerWorkerWithProfile(mvc, "PLUMBING", "SKILLED", postcode, 20, 4, "07:00", "21:00");
    }

    private String book() throws Exception {
        LocalDate date = LocalDate.now(ZoneId.of("Europe/Amsterdam")).plusDays(3);
        String body = mvc.perform(post("/api/bookings")
                        .header("Authorization", customer)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceCode":"PLUMBING","description":"The kitchen tap is leaking.","urgency":"STANDARD",
                                 "date":"%s","windowStart":"10:00","address":{"postcode":"1012 RJ","houseNumber":147}}
                                """.formatted(date)))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions respond(TestUser worker, String offerId, String action) throws Exception {
        return mvc.perform(post("/api/worker/offers/" + offerId + "/" + action).header("Authorization", worker.auth()));
    }

    private ResultActions job(TestUser worker, String bookingId, String action) throws Exception {
        return mvc.perform(post("/api/worker/jobs/" + bookingId + "/" + action).header("Authorization", worker.auth()));
    }

    private ResultActions cancel(String bookingId) throws Exception {
        return mvc.perform(post("/api/bookings/" + bookingId + "/cancel").header("Authorization", customer));
    }

    private boolean hasOpenOffer(TestUser worker) {
        try {
            return openOfferId(worker) != null;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String openOfferId(TestUser worker) throws Exception {
        List<String> ids = JsonPath.read(TestUsers.workerOffers(mvc, worker), "$[?(@.status == 'OFFERED')].id");
        return ids.isEmpty() ? null : ids.getFirst();
    }

    private void makeDue(String offerId) {
        jdbc.sql("UPDATE assignment_offers SET expires_at = now() - interval '1 second' WHERE id = :id")
                .param("id", UUID.fromString(offerId)).update();
    }

    private String offerStatus(String offerId) {
        return jdbc.sql("SELECT status FROM assignment_offers WHERE id = :id")
                .param("id", UUID.fromString(offerId)).query(String.class).single();
    }

    private String reservationStatus(String bookingId, TestUser worker) {
        return reservations.statusForBooking(UUID.fromString(bookingId), worker.id());
    }

    private String bookingJson(String bookingId) throws Exception {
        return mvc.perform(get("/api/bookings/" + bookingId).header("Authorization", customer))
                .andReturn().getResponse().getContentAsString();
    }

    private String bookingStatus(String bookingId) throws Exception {
        return JsonPath.read(bookingJson(bookingId), "$.status");
    }
}
