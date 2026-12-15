package studio.quedena.gqgate.starter.console;

import studio.quedena.gqgate.starter.model.*;

import java.util.List;

/** JSON shapes of {@code GET /console/catalog}. */
public final class GQGateCatalog {
    private GQGateCatalog() {
    }

    public record Catalog(String contractVersion, List<Metric> metrics, List<Resource> resources) {
    }

    public record Metric(String id, String title, String subtitle, String section, GQGateWidget widget,
                         GQGateUnit unit, String currency, boolean period) {
    }

    public record Resource(String id, String title, String subtitle, boolean searchable,
                           List<Column> columns, List<Action> actions) {
    }

    public record Column(String id, String label, GQGateColumnType type) {
    }

    public record Action(String id, String title, GQGateActionScope scope, boolean danger, String confirmation,
                         AvailableWhen availableWhen, List<Field> fields) {
    }

    /** Null when the action is always available. */
    public record AvailableWhen(String column, List<String> values) {
    }

    public record Field(String id, String label, GQGateFieldType type, boolean required, List<String> options) {
    }
}
