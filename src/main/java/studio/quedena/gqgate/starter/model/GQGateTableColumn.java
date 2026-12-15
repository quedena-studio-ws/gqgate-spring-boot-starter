package studio.quedena.gqgate.starter.model;

/** Column of a TABLE metric; AUTO is not allowed here. */
public record GQGateTableColumn(String id, String label, GQGateColumnType type) {
}
