package studio.quedena.gqgate.starter.model;

/** GQ Gate administrator who requested an action and the request's idempotency key, for the application's own audit. */
public record GQGateOperator(String id, String idempotencyKey) {
}
