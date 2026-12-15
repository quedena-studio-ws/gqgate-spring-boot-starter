package studio.quedena.gqgate.starter.model;

import java.util.List;
import java.util.Map;

/** TABLE metric data: every row maps column ids to values. */
public record GQGateTable(List<GQGateTableColumn> columns, List<Map<String, Object>> rows) {
    public GQGateTable {
        columns = List.copyOf(columns);
        rows = List.copyOf(rows);
    }
}
