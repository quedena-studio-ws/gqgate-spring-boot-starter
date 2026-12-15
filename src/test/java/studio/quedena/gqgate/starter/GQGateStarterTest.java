package studio.quedena.gqgate.starter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SampleApplication.class, properties = {
        "gqgate.token-sha256=" + GQGateStarterTest.HASH, "gqgate.role-cardinality=SINGLE"})
class GQGateStarterTest {
    static final String TOKEN = "integration-token";
    static final String HASH = "521bc8ca01307d0189b55a19da738e39c7204f7077e0076e803026e32b2f9383";

    @Autowired
    WebApplicationContext context;
    @Autowired
    SampleApplication.Banks banks;
    MockMvc mvc;

    static String hash(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    @BeforeEach
    void reset() {
        // Built by hand: the MockMvc test auto-configuration moved packages in Spring Boot 4.
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build();
        banks.calls.clear();
    }

    MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + TOKEN);
    }

    MockHttpServletRequestBuilder action(String path, String json) {
        return auth(post("/api/v1/gqgate/console/resources/banks" + path)).header("Idempotency-Key", "key-1")
                .header("X-GQGate-Operator", "admin-7").contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    void hashConstantMatchesToken() throws Exception {
        assertThat(hash(TOKEN)).isEqualTo(HASH);
    }

    @Test
    void rejectsMissingAndWrongTokens() throws Exception {
        mvc.perform(get("/api/v1/gqgate/capabilities")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(get("/api/v1/gqgate/console/catalog").header("Authorization", "Bearer wrong"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void serviceTokenDoesNotAuthenticateApplicationRoutes() throws Exception {
        mvc.perform(auth(get("/api/v1/other"))).andExpect(status().is4xxClientError());
    }

    @Test
    void capabilitiesAdvertiseContractTwo() throws Exception {
        mvc.perform(auth(get("/api/v1/gqgate/capabilities"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.contractVersion").value("2"))
                .andExpect(jsonPath("$.roleCardinality").value("SINGLE"))
                .andExpect(jsonPath("$.console").value(true));
    }

    @Test
    void catalogDescribesMetricsAndResources() throws Exception {
        mvc.perform(auth(get("/api/v1/gqgate/console/catalog"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.contractVersion").value("2"))
                .andExpect(jsonPath("$.metrics[*].id", contains("users.registered", "movements.daily", "sales.total")))
                .andExpect(jsonPath("$.metrics[0].widget").value("KPI"))
                .andExpect(jsonPath("$.metrics[0].subtitle").value("Total"))
                .andExpect(jsonPath("$.metrics[1].period").value(true))
                .andExpect(jsonPath("$.metrics[2].currency").value("PEN"))
                .andExpect(jsonPath("$.resources[0].id").value("banks"))
                .andExpect(jsonPath("$.resources[0].searchable").value(true))
                .andExpect(jsonPath("$.resources[0].columns[*].type", contains("TEXT", "BOOLEAN")))
                .andExpect(jsonPath("$.resources[0].actions[*].id", contains("create", "rename", "deactivate")))
                .andExpect(jsonPath("$.resources[0].actions[0].scope").value("COLLECTION"))
                .andExpect(jsonPath("$.resources[0].actions[0].fields[1].type").value("ENUM"))
                .andExpect(jsonPath("$.resources[0].actions[0].fields[1].options", contains("BANK", "WALLET")))
                .andExpect(jsonPath("$.resources[0].actions[0].fields[2].required").value(false))
                .andExpect(jsonPath("$.resources[0].actions[2].danger").value(true))
                .andExpect(jsonPath("$.resources[0].actions[2].confirmation").value("El banco dejará de ofrecerse"))
                .andExpect(jsonPath("$.resources[0].actions[0].availableWhen").doesNotExist())
                .andExpect(jsonPath("$.resources[0].actions[2].availableWhen.column").value("active"))
                .andExpect(jsonPath("$.resources[0].actions[2].availableWhen.values", contains("true")));
    }

    @Test
    void metricsReturnWidgetData() throws Exception {
        mvc.perform(auth(get("/api/v1/gqgate/console/metrics/users.registered"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.widget").value("KPI")).andExpect(jsonPath("$.value").value(42));
        mvc.perform(auth(get("/api/v1/gqgate/console/metrics/movements.daily").param("from", "2026-12-01").param("to", "2026-12-05")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.points[0].date").value("2026-12-01"))
                .andExpect(jsonPath("$.points[1].value").value(5));
    }

    @Test
    void periodMetricsValidateTheRange() throws Exception {
        mvc.perform(auth(get("/api/v1/gqgate/console/metrics/movements.daily"))).andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/v1/gqgate/console/metrics/movements.daily").param("from", "2026-12-05").param("to", "2026-12-01")))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/v1/gqgate/console/metrics/movements.daily").param("from", "bad").param("to", "2026-12-01")))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/v1/gqgate/console/metrics/unknown"))).andExpect(status().isNotFound());
    }

    @Test
    void listsResourcesWithPaginationAndSearch() throws Exception {
        mvc.perform(auth(get("/api/v1/gqgate/console/resources/banks").param("size", "1"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("b1"))
                .andExpect(jsonPath("$.content[0].values.name").value("BCP"))
                .andExpect(jsonPath("$.content[0].values.active").value(true))
                .andExpect(jsonPath("$.content[0].values.id").doesNotExist())
                .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(auth(get("/api/v1/gqgate/console/resources/banks").param("query", "BBVA")))
                .andExpect(jsonPath("$.content[*].id", contains("b2")));
        mvc.perform(auth(get("/api/v1/gqgate/console/resources/banks").param("size", "101"))).andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/v1/gqgate/console/resources/unknown"))).andExpect(status().isNotFound());
    }

    @Test
    void executesCollectionActionWithOperator() throws Exception {
        mvc.perform(action("/actions/create", "{\"fields\":{\"name\":\" Interbank \",\"kind\":\"BANK\",\"since\":\"2026-01-01\"}}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("Banco agregado"));
        mvc.perform(action("/actions/create", "{\"fields\":{\"name\":\"Caja\",\"kind\":\"WALLET\",\"branches\":12,\"openedAt\":\"2026-12-15T10:30:00-05:00\"}}"))
                .andExpect(status().isOk());
        assertThat(banks.calls).containsExactly("create:Interbank:BANK:2026-01-01:null:null:admin-7:key-1",
                "create:Caja:WALLET:null:12:2026-12-15T15:30:00Z:admin-7:key-1");
    }

    @Test
    void rejectsInvalidFieldsWithoutCallingTheAction() throws Exception {
        mvc.perform(action("/actions/create", "{\"fields\":{\"name\":\"\",\"kind\":\"OTHER\",\"since\":\"x\",\"extra\":1}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("Este campo es obligatorio"))
                .andExpect(jsonPath("$.errors.kind").value("Opción no válida"))
                .andExpect(jsonPath("$.errors.since").value("Debe ser una fecha"))
                .andExpect(jsonPath("$.errors.extra").value("Campo no declarado"));
        mvc.perform(action("/actions/create", "{\"fields\":{\"name\":\"X\",\"kind\":\"BANK\",\"branches\":1.5}}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.branches").exists());
        mvc.perform(action("/actions/create", "{\"fields\":{\"name\":\"Nombre muy largo\",\"kind\":\"BANK\"}}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        assertThat(banks.calls).isEmpty();
    }

    @Test
    void mapsApplicationRejectionsAndConflicts() throws Exception {
        mvc.perform(action("/actions/create", "{\"fields\":{\"name\":\"Duplicado\",\"kind\":\"BANK\"}}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").value("Ya existe un banco con ese nombre"));
        mvc.perform(action("/items/b2/actions/deactivate", "{}")).andExpect(status().isConflict());
        mvc.perform(action("/items/zz/actions/rename", "{\"fields\":{\"name\":\"X\"}}")).andExpect(status().isNotFound());
    }

    @Test
    void executesItemActionsOnlyOnTheItemRoute() throws Exception {
        mvc.perform(action("/items/b1/actions/rename", "{\"fields\":{\"name\":\"BCP Perú\"}}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Acción completada"));
        mvc.perform(action("/items/b1/actions/deactivate", "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Banco desactivado"));
        mvc.perform(action("/actions/rename", "{\"fields\":{\"name\":\"X\"}}")).andExpect(status().isNotFound());
        mvc.perform(action("/items/b1/actions/create", "{\"fields\":{\"name\":\"X\",\"kind\":\"BANK\"}}")).andExpect(status().isNotFound());
        assertThat(banks.calls).containsExactly("rename:b1:BCP Perú", "deactivate:b1");
    }

    @Test
    void actionsRequireIdempotencyKeyAndOperator() throws Exception {
        mvc.perform(auth(post("/api/v1/gqgate/console/resources/banks/items/b1/actions/deactivate")).header("X-GQGate-Operator", "a"))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(post("/api/v1/gqgate/console/resources/banks/items/b1/actions/deactivate")).header("Idempotency-Key", "k"))
                .andExpect(status().isBadRequest());
        assertThat(banks.calls).isEmpty();
    }
}
