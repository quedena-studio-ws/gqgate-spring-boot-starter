package studio.quedena.gqgate.starter.roles;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.web.bind.annotation.*;
import studio.quedena.gqgate.starter.config.GQGateProperties;
import studio.quedena.gqgate.starter.model.*;

import java.util.List;

/** Role routes, registered only when the application supplies a directory. */
@RestController
@RequestMapping(GQGateProperties.BASE_PATH)
public class GQGateRolesController {
    private static final Logger log = LoggerFactory.getLogger(GQGateRolesController.class);
    private final GQGateRoleDirectory directory;

    public GQGateRolesController(GQGateRoleDirectory directory) {
        this.directory = directory;
    }

    public record UsersPage(List<GQGateUser> content, int page, int size, long totalElements, long totalPages) {}
    public record Assignment(String roleId) {}

    @GetMapping("/users")
    public UsersPage users(@RequestParam(required = false) String query,
                           @RequestParam(defaultValue = "0") int page,
                           @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new GQGateRejectedException("Page must be non-negative and size must be between 1 and 100");
        }
        var result = directory.searchUsers(new GQGateQuery(query, page, size));
        long total = result.totalElements();
        return new UsersPage(result.content(), page, size, total, total / size + (total % size == 0 ? 0 : 1));
    }

    @GetMapping("/roles")
    public List<GQGateRole> roles() {
        return directory.roles();
    }

    @GetMapping("/users/{userId}/roles")
    public List<GQGateRole> rolesOf(@PathVariable String userId) {
        return directory.rolesOf(userId).orElseThrow(() -> new GQGateNotFoundException("User not found"));
    }

    @PostMapping("/users/{userId}/roles")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assign(@PathVariable String userId,
                       @RequestHeader(value = "Idempotency-Key", required = false) String key,
                       @RequestHeader(value = "X-GQGate-Operator", required = false) String operator,
                       @RequestBody Assignment input) {
        validateKey(key);
        if (input.roleId() == null || input.roleId().isBlank()) {
            throw new GQGateRejectedException("roleId is required");
        }
        boolean changed = directory.assign(userId, input.roleId(), new GQGateOperator(operator, key));
        logResult("assign", userId, input.roleId(), key, changed);
    }

    @DeleteMapping("/users/{userId}/roles/{roleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable String userId, @PathVariable String roleId,
                       @RequestHeader(value = "Idempotency-Key", required = false) String key,
                       @RequestHeader(value = "X-GQGate-Operator", required = false) String operator) {
        validateKey(key);
        boolean changed = directory.remove(userId, roleId, new GQGateOperator(operator, key));
        logResult("remove", userId, roleId, key, changed);
    }

    // The security firewall may reject header values while MVC binds the arguments,
    // before validateKey can run. Keep this mapping local to the role routes.
    @ExceptionHandler(RequestRejectedException.class)
    public ProblemDetail rejectedHeader(RequestRejectedException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request");
    }

    private static void validateKey(String key) {
        if (key == null || key.isBlank() || key.length() > 255 || key.chars().anyMatch(Character::isISOControl)) {
            throw new GQGateRejectedException("Idempotency-Key header is required (1-255 characters, no control characters)");
        }
    }

    private static void logResult(String action, String userId, String roleId, String key, boolean changed) {
        log.info("GQ Gate role action={} userId={} roleId={} idempotencyKey={} result={}",
                action, userId, roleId, key, changed ? "changed" : "unchanged");
    }
}
