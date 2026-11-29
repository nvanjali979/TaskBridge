package nl.taskbridge.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Registers users through the real API and returns their bearer tokens. */
public final class TestUsers {

    private TestUsers() {
    }

    /** A registered user: the Authorization header value and the user id. */
    public record TestUser(String auth, UUID id) {
    }

    public static String registerCustomer(MockMvc mvc) throws Exception {
        return register(mvc, "customer", null).auth();
    }

    public static String registerWorker(MockMvc mvc) throws Exception {
        return registerWorkerUser(mvc).auth();
    }

    public static TestUser registerWorkerUser(MockMvc mvc) throws Exception {
        return register(mvc, "worker", "+31 6 12345678");
    }

    /**
     * Registers a worker with a complete profile: one skill, a base postcode, and working hours
     * from {@code start} to {@code end} every day of the week.
     */
    public static TestUser registerWorkerWithProfile(MockMvc mvc, String serviceCode, String level, String postcode,
            int maxTravelKm, int maxDailyJobs, String start, String end) throws Exception {
        TestUser worker = registerWorkerUser(mvc);
        StringBuilder hours = new StringBuilder();
        for (int day = 1; day <= 7; day++) {
            hours.append(day > 1 ? "," : "")
                    .append("{\"dayOfWeek\":%d,\"start\":\"%s\",\"end\":\"%s\"}".formatted(day, start, end));
        }
        String certification = serviceCode.equals("BOILER") ? ",\"certificationRef\":\"CO-12345\"" : "";
        int status = mvc.perform(put("/api/worker/profile")
                        .header("Authorization", worker.auth())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"baseAddress":{"postcode":"%s","houseNumber":1},"maxTravelKm":%d,"maxDailyJobs":%d,
                                 "skills":[{"serviceCode":"%s","experienceLevel":"%s"%s}],"workingHours":[%s]}
                                """.formatted(postcode, maxTravelKm, maxDailyJobs, serviceCode, level, certification,
                                hours)))
                .andReturn().getResponse().getStatus();
        if (status != 200) {
            throw new IllegalStateException("Worker profile setup failed with HTTP " + status);
        }
        return worker;
    }

    public static String workerOffers(MockMvc mvc, TestUser worker) throws Exception {
        return mvc.perform(get("/api/worker/offers").header("Authorization", worker.auth()))
                .andReturn().getResponse().getContentAsString();
    }

    private static TestUser register(MockMvc mvc, String type, String phone) throws Exception {
        String email = type + "-" + UUID.randomUUID() + "@example.nl";
        String phoneJson = phone == null ? "" : ",\"phone\":\"" + phone + "\"";
        String body = mvc.perform(post("/api/auth/register/" + type)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password123\",\"fullName\":\"Test User\""
                                + phoneJson + "}"))
                .andReturn().getResponse().getContentAsString();
        return new TestUser("Bearer " + JsonPath.read(body, "$.accessToken"),
                UUID.fromString(JsonPath.read(body, "$.user.id")));
    }
}
