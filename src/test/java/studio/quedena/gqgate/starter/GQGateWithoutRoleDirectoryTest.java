package studio.quedena.gqgate.starter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GQGateWithoutRoleDirectoryTest {
    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    static class Application {}

    @Test
    void absentDirectoryLeavesCapabilitiesAndConsoleAvailable() throws Exception {
        try (var context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context, "gqgate.token-sha256=" + GQGateStarterTest.HASH);
            context.register(Application.class);
            context.refresh();
            var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            for (String route : new String[]{"/users", "/roles", "/users/u1/roles"}) {
                mvc.perform(get("/api/v1/gqgate" + route).header("Authorization", "Bearer " + GQGateStarterTest.TOKEN))
                        .andExpect(status().isNotFound());
            }
            mvc.perform(get("/api/v1/gqgate/capabilities").header("Authorization", "Bearer " + GQGateStarterTest.TOKEN))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.console").value(true));
            mvc.perform(get("/api/v1/gqgate/console/catalog").header("Authorization", "Bearer " + GQGateStarterTest.TOKEN))
                    .andExpect(status().isOk());
        }
    }
}
