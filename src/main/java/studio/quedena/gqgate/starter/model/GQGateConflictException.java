package studio.quedena.gqgate.starter.model;

/** Domain rule that blocks the action in the current state; answered as 409. */
public class GQGateConflictException extends RuntimeException {
    public GQGateConflictException(String message) {
        super(message);
    }
}
