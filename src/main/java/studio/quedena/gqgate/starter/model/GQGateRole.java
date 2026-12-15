package studio.quedena.gqgate.starter.model;

import java.util.List;

/** Role available for assignment in the application. */
public record GQGateRole(String id, String name, String description, List<String> permissions) {
    public GQGateRole {
        permissions = List.copyOf(permissions);
    }
}
