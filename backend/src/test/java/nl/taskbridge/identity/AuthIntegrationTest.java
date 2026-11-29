package nl.taskbridge.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import nl.taskbridge.TestcontainersConfiguration;
import nl.taskbridge.worker.domain.WorkerStatus;
import nl.taskbridge.worker.infrastructure.WorkerProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class AuthIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    WorkerProfileRepository workerProfiles;

    @Test
    void registersCustomerAndReturnsUsableToken() throws Exception {
        String email = uniqueEmail();
        String body = registerCustomer(email, "Password123")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(body, "$.accessToken");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Anna de Vries"));
    }

    @Test
    void emailIsCaseInsensitive() throws Exception {
        String email = uniqueEmail();
        registerCustomer(email.toUpperCase(), "Password123").andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value(email));
        registerCustomer(email, "Password123").andExpect(status().isConflict());
        login(email.toUpperCase(), "Password123").andExpect(status().isOk());
    }

    @Test
    void registeringWorkerCreatesPendingProfile() throws Exception {
        String body = mvc.perform(post("/api/auth/register/worker")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"Password123","fullName":"Jan Bakker","phone":"+31 6 12345678"}
                                """.formatted(uniqueEmail())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("WORKER"))
                .andReturn().getResponse().getContentAsString();

        UUID workerId = UUID.fromString(JsonPath.read(body, "$.user.id"));
        assertThat(workerProfiles.findById(workerId))
                .hasValueSatisfying(p -> assertThat(p.getStatus()).isEqualTo(WorkerStatus.PENDING_VERIFICATION));

        String token = JsonPath.read(body, "$.accessToken");
        mvc.perform(get("/api/worker/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_VERIFICATION"));
    }

    @Test
    void workerRegistrationRequiresPhone() throws Exception {
        mvc.perform(post("/api/auth/register/worker")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"Password123","fullName":"Jan Bakker"}
                                """.formatted(uniqueEmail())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.phone", notNullValue()));
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String email = uniqueEmail();
        registerCustomer(email, "Password123").andExpect(status().isCreated());
        registerCustomer(email, "Password123")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Email already registered"));
    }

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        registerCustomer("not-an-email", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email", notNullValue()))
                .andExpect(jsonPath("$.errors.password", notNullValue()));
    }

    @Test
    void loginSucceedsWithCorrectPasswordOnly() throws Exception {
        String email = uniqueEmail();
        registerCustomer(email, "Password123").andExpect(status().isCreated());

        login(email, "Password123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()));
        login(email, "WrongPassword")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password."));
        login(uniqueEmail(), "Password123")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password."));
    }

    @Test
    void bootstrapAdminCanLogIn() throws Exception {
        login("admin@test.local", "AdminPassword1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    @Test
    void protectedEndpointsRequireValidToken() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotUseWorkerEndpoints() throws Exception {
        String body = registerCustomer(uniqueEmail(), "Password123").andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");
        mvc.perform(get("/api/worker/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private ResultActions registerCustomer(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/register/customer")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s","fullName":"Anna de Vries"}
                        """.formatted(email, password)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, password)));
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@example.nl";
    }
}
