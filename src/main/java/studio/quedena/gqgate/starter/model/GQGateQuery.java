package studio.quedena.gqgate.starter.model;

/** Listing request: optional search text and a validated page (page >= 0, size 1-100). */
public record GQGateQuery(String query, int page, int size) {
    public long offset() {
        return (long) page * size;
    }
}
