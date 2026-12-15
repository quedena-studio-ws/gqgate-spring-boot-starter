package studio.quedena.gqgate.starter.model;

import java.util.Map;

/** Business rejection of an action input; answered as 400 with per-field errors. */
public class GQGateRejectedException extends RuntimeException {
    private final Map<String, String> fieldErrors;

    public GQGateRejectedException(String message) {
        this(message, Map.of());
    }

    public GQGateRejectedException(String message, Map<String, String> fieldErrors) {
        super(message);
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
