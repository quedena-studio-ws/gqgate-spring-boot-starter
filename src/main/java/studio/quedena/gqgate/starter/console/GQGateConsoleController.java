package studio.quedena.gqgate.starter.console;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;
import studio.quedena.gqgate.starter.config.GQGateProperties;
import studio.quedena.gqgate.starter.model.GQGateOperator;

import java.time.LocalDate;
import java.util.Map;

/** Console routes of the GQ Gate STANDARD contract v2. */
@RestController
@RequestMapping(GQGateProperties.BASE_PATH + "/console")
public class GQGateConsoleController {
    private static final Logger log = LoggerFactory.getLogger(GQGateConsoleController.class);

    private final GQGateConsoleRegistry registry;
    private final GQGateConsoleService service;

    public GQGateConsoleController(GQGateConsoleRegistry registry, GQGateConsoleService service) {
        this.registry = registry;
        this.service = service;
    }

    @GetMapping("/catalog")
    public GQGateCatalog.Catalog catalog() {
        return registry.catalog();
    }

    @GetMapping("/metrics/{metricId}")
    public Map<String, Object> metric(@PathVariable String metricId,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.metric(metricId, from, to);
    }

    @GetMapping("/resources/{resourceId}")
    public Map<String, Object> list(@PathVariable String resourceId, @RequestParam(required = false) String query,
                                    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.list(resourceId, query, page, size);
    }

    @PostMapping("/resources/{resourceId}/actions/{actionId}")
    public Map<String, Object> collectionAction(@PathVariable String resourceId, @PathVariable String actionId,
                                                @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                                @RequestHeader(value = "X-GQGate-Operator", required = false) String operator,
                                                @RequestBody(required = false) JsonNode body) {
        return act(resourceId, actionId, null, key, operator, body);
    }

    @PostMapping("/resources/{resourceId}/items/{itemId}/actions/{actionId}")
    public Map<String, Object> itemAction(@PathVariable String resourceId, @PathVariable String itemId,
                                          @PathVariable String actionId,
                                          @RequestHeader(value = "Idempotency-Key", required = false) String key,
                                          @RequestHeader(value = "X-GQGate-Operator", required = false) String operator,
                                          @RequestBody(required = false) JsonNode body) {
        return act(resourceId, actionId, itemId, key, operator, body);
    }

    private Map<String, Object> act(String resourceId, String actionId, String itemId, String key, String operator,
                                    JsonNode body) {
        if (key == null || key.isBlank() || key.length() > 255) {
            throw new GQGateConsoleService.InvalidRequestException("Idempotency-Key header is required (1-255 characters)", Map.of());
        }
        if (operator == null || operator.isBlank() || operator.length() > 255) {
            throw new GQGateConsoleService.InvalidRequestException("X-GQGate-Operator header is required (1-255 characters)", Map.of());
        }
        log.info("GQ Gate console action resource={} action={} item={} operator={} idempotencyKey={}",
                resourceId, actionId, itemId, operator, key);
        return service.act(resourceId, actionId, itemId, body, new GQGateOperator(operator, key));
    }
}
