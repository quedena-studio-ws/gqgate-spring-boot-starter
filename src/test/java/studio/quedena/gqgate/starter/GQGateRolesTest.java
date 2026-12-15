package studio.quedena.gqgate.starter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import studio.quedena.gqgate.starter.model.GQGateQuery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = SampleApplication.class, properties = {
        "gqgate.token-sha256=" + GQGateStarterTest.HASH, "gqgate.role-cardinality=MULTIPLE"})
class GQGateRolesTest {
    static final String BASE = "/api/v1/gqgate";
    @Autowired WebApplicationContext context;
    @Autowired SampleApplication.RoleDirectory directory;
    MockMvc mvc;

    @BeforeEach
    void reset() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        directory.reset();
    }

    MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + GQGateStarterTest.TOKEN);
    }

    MockHttpServletRequestBuilder assign(String user, String body) {
        return auth(post(BASE + "/users/" + user + "/roles")).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void tokenRequiredForEveryRoleRoute() throws Exception {
        for (var request : new MockHttpServletRequestBuilder[]{get(BASE + "/users"), get(BASE + "/roles"),
                get(BASE + "/users/u1/roles"), post(BASE + "/users/u1/roles"), delete(BASE + "/users/u1/roles/reader")}) {
            mvc.perform(request).andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        }
        mvc.perform(get(BASE + "/users").header("Authorization", "Bearer wrong")).andExpect(status().isUnauthorized());
        assertThat(directory.calls).isEmpty();
        assertThat(directory.queries).isEmpty();
    }

    @Test
    void usersDefaultSearchAndPagination() throws Exception {
        mvc.perform(auth(get(BASE + "/users"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains("u1", "u2")))
                .andExpect(jsonPath("$.content[0].displayName").value("Alice"))
                .andExpect(jsonPath("$.content[0].email").value("alice@example.test"))
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(1));
        mvc.perform(auth(get(BASE + "/users").param("query", "u1"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains("u1")))
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.totalPages").value(1));
        mvc.perform(auth(get(BASE + "/users").param("page", "1").param("size", "1"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains("u2")))
                .andExpect(jsonPath("$.page").value(1)).andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(auth(get(BASE + "/users").param("size", "100").param("query", "absent"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0))).andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
        assertThat(directory.queries).containsExactly(new GQGateQuery(null, 0, 20), new GQGateQuery("u1", 0, 20),
                new GQGateQuery(null, 1, 1), new GQGateQuery("absent", 0, 100));
    }

    @Test
    void rejectsInvalidPaginationBeforeDirectory() throws Exception {
        for (String size : new String[]{"0", "101", "bad"}) {
            mvc.perform(auth(get(BASE + "/users").param("size", size))).andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        }
        mvc.perform(auth(get(BASE + "/users").param("page", "-1"))).andExpect(status().isBadRequest());
        assertThat(directory.queries).isEmpty();
        assertThat(directory.calls).isEmpty();
        mvc.perform(auth(get(BASE + "/users/u1/roles"))).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void listsRolesAndDistinguishesUnknownUserFromNoRoles() throws Exception {
        mvc.perform(auth(get(BASE + "/roles"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains("reader", "baseline")))
                .andExpect(jsonPath("$[0].name").value("Reader"))
                .andExpect(jsonPath("$[0].description").value("Read access"))
                .andExpect(jsonPath("$[0].permissions", contains("read")));
        mvc.perform(auth(get(BASE + "/users/u1/roles"))).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(auth(get(BASE + "/users/unknown/roles"))).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void repeatedAssignmentsAndRemovalsReachDirectoryWithKey(CapturedOutput output) throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(assign("u1", "{\"roleId\":\"reader\"}").header("Idempotency-Key", "assign-key"))
                    .andExpect(status().isNoContent()).andExpect(content().string(""));
        }
        mvc.perform(auth(get(BASE + "/users/u1/roles"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains("reader")));
        for (int i = 0; i < 2; i++) {
            mvc.perform(auth(delete(BASE + "/users/u1/roles/reader")).header("Idempotency-Key", "remove-key")
                    .header("X-GQGate-Operator", "admin"))
                    .andExpect(status().isNoContent()).andExpect(content().string(""));
        }
        mvc.perform(auth(get(BASE + "/users/u1/roles"))).andExpect(status().isOk()).andExpect(content().json("[]"));
        assertThat(directory.calls).containsExactly("assign:u1:reader:null:assign-key", "assign:u1:reader:null:assign-key",
                "rolesOf:u1", "remove:u1:reader:admin:remove-key", "remove:u1:reader:admin:remove-key", "rolesOf:u1");
        assertThat(output.getOut()).contains(
                "action=assign userId=u1 roleId=reader idempotencyKey=assign-key result=changed",
                "action=assign userId=u1 roleId=reader idempotencyKey=assign-key result=unchanged",
                "action=remove userId=u1 roleId=reader idempotencyKey=remove-key result=changed",
                "action=remove userId=u1 roleId=reader idempotencyKey=remove-key result=unchanged")
                .doesNotContain(GQGateStarterTest.TOKEN);
    }

    @Test
    void invalidKeysNeverReachDirectory() throws Exception {
        for (String key : new String[]{null, "", " ", "k".repeat(256), "bad\nkey", "bad\u007fkey", "bad\u0085key"}) {
            var post = assign("u1", "{\"roleId\":\"reader\"}");
            var delete = auth(delete(BASE + "/users/u1/roles/reader"));
            if (key != null) { post.header("Idempotency-Key", key); delete.header("Idempotency-Key", key); }
            mvc.perform(post).andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
            mvc.perform(delete).andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        }
        assertThat(directory.calls).isEmpty();
        mvc.perform(auth(get(BASE + "/users/u1/roles"))).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void invalidBodiesNeverReachDirectory() throws Exception {
        for (String body : new String[]{"{}", "{\"roleId\":null}", "{\"roleId\":\"\"}", "{\"roleId\":\"  \"}", "", "{"}) {
            mvc.perform(assign("u1", body).header("Idempotency-Key", "k"))
                    .andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        }
        assertThat(directory.calls).isEmpty();
        mvc.perform(auth(get(BASE + "/users/u1/roles"))).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void keyLengthBoundariesAccepted() throws Exception {
        for (String key : new String[]{"k", "k".repeat(255)}) {
            mvc.perform(assign("u1", "{\"roleId\":\"reader\"}").header("Idempotency-Key", key)).andExpect(status().isNoContent());
        }
        assertThat(directory.calls).containsExactly("assign:u1:reader:null:k", "assign:u1:reader:null:" + "k".repeat(255));
    }

    @Test
    void domainNotFoundAndConflictUseProblemDetail() throws Exception {
        for (String user : new String[]{"u1", "unknown"}) {
            mvc.perform(assign(user, "{\"roleId\":\"unknown\"}").header("Idempotency-Key", "k"))
                    .andExpect(status().isNotFound()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
            mvc.perform(auth(delete(BASE + "/users/" + user + "/roles/unknown")).header("Idempotency-Key", "k"))
                    .andExpect(status().isNotFound());
        }
        mvc.perform(assign("u1", "{\"roleId\":\"baseline\"}").header("Idempotency-Key", "k"))
                .andExpect(status().isConflict()).andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(auth(delete(BASE + "/users/u1/roles/baseline")).header("Idempotency-Key", "k"))
                .andExpect(status().isConflict());
        mvc.perform(auth(get(BASE + "/users/u1/roles"))).andExpect(status().isOk()).andExpect(content().json("[]"));
    }
}
