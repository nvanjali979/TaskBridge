package nl.taskbridge.catalogue;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import nl.taskbridge.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class CatalogueIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void listsAllNineServicesPubliclyInDisplayOrder() throws Exception {
        mvc.perform(get("/api/services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(9)))
                .andExpect(jsonPath("$[0].code").value("PLUMBING"))
                .andExpect(jsonPath("$[0].fromPrice").value(131.00))
                .andExpect(jsonPath("$[8].code").value("FURNITURE_ASSEMBLY"));
    }

    @Test
    void boilerWorkRequiresCertification() throws Exception {
        mvc.perform(get("/api/services/BOILER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiredCertification").value("CO_SAFETY"));
    }

    @Test
    void unknownServiceIsNotFound() throws Exception {
        mvc.perform(get("/api/services/ROOFING")).andExpect(status().isNotFound());
    }

    @Test
    void listsArrivalWindows() throws Exception {
        mvc.perform(get("/api/arrival-windows"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].start").value("08:00:00"))
                .andExpect(jsonPath("$[5].outOfHours").value(true));
    }

    @Test
    void estimatesPriceWithSurcharges() throws Exception {
        mvc.perform(post("/api/pricing/estimate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceCode":"PLUMBING","urgency":"URGENT","date":"2026-12-05","windowStart":"10:00"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.net").value(229.50))
                .andExpect(jsonPath("$.surcharges[0].type").value("URGENT"))
                .andExpect(jsonPath("$.surcharges[1].type").value("WEEKEND"));
    }

    @Test
    void estimateRejectsUnsupportedWindow() throws Exception {
        mvc.perform(post("/api/pricing/estimate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"serviceCode":"PLUMBING","urgency":"STANDARD","date":"2026-12-05","windowStart":"09:00"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.windowStart").exists());
    }
}
