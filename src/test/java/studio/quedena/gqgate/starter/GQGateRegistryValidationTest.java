package studio.quedena.gqgate.starter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import studio.quedena.gqgate.starter.annotation.*;
import studio.quedena.gqgate.starter.config.GQGateAutoConfiguration;
import studio.quedena.gqgate.starter.model.*;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GQGateRegistryValidationTest {
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(
            JacksonAutoConfiguration.class, WebMvcAutoConfiguration.class, SecurityAutoConfiguration.class, GQGateAutoConfiguration.class));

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

    @GQGateResource(id = "r", title = "R")
    static class DangerWithoutConfirmation {
        @GQGateList(row = Row.class)
        GQGatePage<Row> list(GQGateQuery query) {
            return new GQGatePage<>(List.of(), 0);
        }

        @GQGateAction(id = "d", title = "D", danger = true)
        void delete(@GQGateItemId String id) {
        }
    }

    @GQGateResource(id = "r", title = "R")
    static class ItemWithoutId {
        @GQGateList(row = Row.class)
        GQGatePage<Row> list(GQGateQuery query) {
            return new GQGatePage<>(List.of(), 0);
        }

        @GQGateAction(id = "d", title = "D")
        void delete() {
        }
    }

    @Test
    void failsStartupOnDeclarationsOutsideTheContract() {
        for (Class<?> type : List.of(WrongReturn.class, BadId.class, CurrencyWithoutCode.class,
                DangerWithoutConfirmation.class, ItemWithoutId.class)) {
            runner.withBean(type).run(context -> assertThat(context).hasFailed());
        }
    }

    @Test
    void startsWithoutDeclarations() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(studio.quedena.gqgate.starter.console.GQGateConsoleRegistry.class).catalog().metrics()).isEmpty();
        });
    }
}
