package nl.taskbridge.worker;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import nl.taskbridge.TestcontainersConfiguration;
import nl.taskbridge.shared.geo.GeocodingPort;
import nl.taskbridge.support.TestGeocoder;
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
class WorkerProfileIntegrationTest {

    private static final String VALID_PROFILE = """
            {"baseAddress":{"postcode":"1016 AA","houseNumber":12},"maxTravelKm":20,"maxDailyJobs":3,
             "skills":[{"serviceCode":"PLUMBING","experienceLevel":"EXPERT"},
                       {"serviceCode":"BOILER","experienceLevel":"SKILLED","certificationRef":"CO-998877"}],
             "workingHours":[{"dayOfWeek":1,"start":"08:00","end":"17:00"},{"dayOfWeek":3,"start":"09:00","end":"18:00"}]}
            """;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    GeocodingPort geocoder;

    String worker;

    @BeforeEach
    void setUp() throws Exception {
        TestGeocoder.stub(geocoder);
        worker = TestUsers.registerWorker(mvc);
    }

    @Test
    void newWorkerProfileIsIncomplete() throws Exception {
        mvc.perform(get("/api/worker/profile").header("Authorization", worker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.complete").value(false))
                .andExpect(jsonPath("$.skills", hasSize(0)));
    }

    @Test
    void savesCompleteProfileWithVerifiedAddress() throws Exception {
        save(VALID_PROFILE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complete").value(true))
                .andExpect(jsonPath("$.baseAddress.street").value("Prinsengracht"))
                .andExpect(jsonPath("$.baseAddress.postcode").value("1016AA"))
                .andExpect(jsonPath("$.maxTravelKm").value(20))
                .andExpect(jsonPath("$.skills", hasSize(2)))
                .andExpect(jsonPath("$.skills[0].serviceCode").value("BOILER"))
                .andExpect(jsonPath("$.skills[0].certificationRef").value("CO-998877"))
                .andExpect(jsonPath("$.workingHours", hasSize(2)))
                .andExpect(jsonPath("$.workingHours[0].start").value("08:00:00"));

        // Saving again replaces skills and hours rather than adding to them.
        save(VALID_PROFILE).andExpect(jsonPath("$.skills", hasSize(2)));
    }

    @Test
    void boilerWorkNeedsCertificationNumber() throws Exception {
        save(VALID_PROFILE.replace(",\"certificationRef\":\"CO-998877\"", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['skills[1].certificationRef']").exists());
    }

    @Test
    void rejectsUnknownService() throws Exception {
        save(VALID_PROFILE.replace("\"PLUMBING\"", "\"ROOFING\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['skills[0].serviceCode']").exists());
    }

    @Test
    void rejectsHoursThatEndBeforeTheyStart() throws Exception {
        save(VALID_PROFILE.replace("\"end\":\"17:00\"", "\"end\":\"07:00\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['workingHours[0].end']").exists());
    }

    @Test
    void rejectsTheSameDayTwice() throws Exception {
        save(VALID_PROFILE.replace("\"dayOfWeek\":3", "\"dayOfWeek\":1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['workingHours[1].dayOfWeek']").exists());
    }

    @Test
    void requiresAtLeastOneSkill() throws Exception {
        save(VALID_PROFILE.replaceAll("(?s)\"skills\":\\[.*?\\}\\],", "\"skills\":[],"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.skills").exists());
    }

    @Test
    void rejectsUnknownBaseAddress() throws Exception {
        save(VALID_PROFILE.replace("1016 AA", "9999 ZZ"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.houseNumber").exists());
    }

    @Test
    void onlyWorkersHaveAProfile() throws Exception {
        String customer = TestUsers.registerCustomer(mvc);
        mvc.perform(put("/api/worker/profile").header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_PROFILE))
                .andExpect(status().isForbidden());
    }

    private ResultActions save(String body) throws Exception {
        return mvc.perform(put("/api/worker/profile")
                .header("Authorization", worker)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
