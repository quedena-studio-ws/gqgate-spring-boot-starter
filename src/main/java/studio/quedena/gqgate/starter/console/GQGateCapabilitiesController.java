package studio.quedena.gqgate.starter.console;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import studio.quedena.gqgate.starter.config.GQGateProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/** {@code GET /api/v1/gqgate/capabilities}: contract version 2, role cardinality and console support. */
@RestController
@RequestMapping(GQGateProperties.BASE_PATH)
public class GQGateCapabilitiesController {
    private final GQGateProperties properties;

    public GQGateCapabilitiesController(GQGateProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/capabilities")
    public Map<String, Object> capabilities() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("contractVersion", "2");
        body.put("roleCardinality", properties.getRoleCardinality());
        body.put("console", true);
        return body;
    }
}
