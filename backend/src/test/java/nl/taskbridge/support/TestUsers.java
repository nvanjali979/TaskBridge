package nl.taskbridge.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.UUID;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Registers users through the real API and returns their bearer tokens. */
public final class TestUsers {

    private TestUsers() {
    }

    public static String registerCustomer(MockMvc mvc) throws Exception {
        return register(mvc, "customer", null);
    }

    public static String registerWorker(MockMvc mvc) throws Exception {
        return register(mvc, "worker", "+31 6 12345678");
    }

    private static String register(MockMvc mvc, String type, String phone) throws Exception {
        String email = type + "-" + UUID.randomUUID() + "@example.nl";
        String phoneJson = phone == null ? "" : ",\"phone\":\"" + phone + "\"";
        String body = mvc.perform(post("/api/auth/register/" + type)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password123\",\"fullName\":\"Test User\""
                                + phoneJson + "}"))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }
}
