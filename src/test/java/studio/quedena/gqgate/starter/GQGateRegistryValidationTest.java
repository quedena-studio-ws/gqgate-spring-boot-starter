package studio.quedena.gqgate.starter;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import studio.quedena.gqgate.starter.annotation.*;
import studio.quedena.gqgate.starter.console.GQGateConsoleRegistry;
import studio.quedena.gqgate.starter.model.*;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Startup validation with a plain context, independent of the Spring Boot version. */
class GQGateRegistryValidationTest {

    static class WrongReturn {
        @GQGateMetric(id = "x", title = "X", widget = GQGateWidget.TIME_SERIES)
        long value() {
            return 1;
        }
    }

    static class BadId {
        @GQGateMetric(id = "Bad Id", title = "X", widget = GQGateWidget.KPI)
        long value() {
            return 1;
        }
    }

    static class CurrencyWithoutCode {
        @GQGateMetric(id = "x", title = "X", widget = GQGateWidget.KPI, unit = GQGateUnit.CURRENCY)
        long value() {
            return 1;
        }
    }

    record Row(String id, @GQGateColumn(label = "N") String name) {
    }

    abstract static class Listing {
        @GQGateList(row = Row.class)
        GQGatePage<Row> list(GQGateQuery query) {
            return new GQGatePage<>(List.of(), 0);
        }
    }

    @GQGateResource(id = "r", title = "R")
    static class DangerWithoutConfirmation extends Listing {
        @GQGateAction(id = "d", title = "D", danger = true)
        void delete(@GQGateItemId String id) {
        }
    }

    @GQGateResource(id = "r", title = "R")
    static class ItemWithoutId extends Listing {
        @GQGateAction(id = "d", title = "D")
        void delete() {
        }
    }

    @GQGateResource(id = "r", title = "R")
    static class UnknownWhenColumn extends Listing {
        @GQGateAction(id = "d", title = "D", availableWhen = @GQGateWhen(column = "status", values = "x"))
        void delete(@GQGateItemId String id) {
        }
    }

    @GQGateResource(id = "r", title = "R")
    static class WhenWithoutValues extends Listing {
        @GQGateAction(id = "d", title = "D", availableWhen = @GQGateWhen(column = "name"))
        void delete(@GQGateItemId String id) {
        }
    }

    @GQGateResource(id = "r", title = "R")
    static class WhenOnCollection extends Listing {
        @GQGateAction(id = "c", title = "C", scope = GQGateActionScope.COLLECTION,
                availableWhen = @GQGateWhen(column = "name", values = "x"))
        void create() {
        }
    }

    static AnnotationConfigApplicationContext context(Class<?>... beans) {
        var context = new AnnotationConfigApplicationContext();
        context.registerBean(GQGateConsoleRegistry.class, () -> new GQGateConsoleRegistry(context.getBeanFactory()));
        for (Class<?> bean : beans) {
            context.registerBean(bean);
        }
        return context;
    }

    @Test
    void failsStartupOnDeclarationsOutsideTheContract() {
        var expected = java.util.Map.of(WrongReturn.class, "does not match widget", BadId.class, "id must match",
                CurrencyWithoutCode.class, "ISO 4217", DangerWithoutConfirmation.class, "confirmation text",
                ItemWithoutId.class, "@GQGateItemId", UnknownWhenColumn.class, "is not a declared column",
                WhenWithoutValues.class, "non-blank values", WhenOnCollection.class, "only to ITEM actions");
        expected.forEach((type, message) -> {
            try (var context = context(type)) {
                assertThatThrownBy(context::refresh).as(type.getSimpleName()).hasStackTraceContaining(message);
            }
        });
    }

    @Test
    void startsWithoutDeclarations() {
        try (var context = context()) {
            context.refresh();
            assertThat(context.getBean(GQGateConsoleRegistry.class).catalog().metrics()).isEmpty();
        }
    }
}
