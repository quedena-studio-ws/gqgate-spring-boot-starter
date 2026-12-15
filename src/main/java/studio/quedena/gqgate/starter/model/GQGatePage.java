package studio.quedena.gqgate.starter.model;

import java.util.List;

/** One page of resource rows plus the total number of matching rows. */
public record GQGatePage<T>(List<T> content, long totalElements) {
    public GQGatePage {
        content = List.copyOf(content);
        if (totalElements < content.size()) {
            throw new IllegalArgumentException("totalElements cannot be lower than the page content");
        }
    }
}
