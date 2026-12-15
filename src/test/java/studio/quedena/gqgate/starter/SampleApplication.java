package studio.quedena.gqgate.starter;

import jakarta.validation.constraints.Size;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import studio.quedena.gqgate.starter.annotation.*;
import studio.quedena.gqgate.starter.model.*;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

@SpringBootApplication
public class SampleApplication {

    @Bean
    SecurityFilterChain appChain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).build();
    }

    @RestController
    static class OtherController {
        @GetMapping("/api/v1/other")
        String other() {
            return "other";
        }
    }

    @Component
    static class Metrics {
        @GQGateMetric(id = "users.registered", title = "Usuarios registrados", subtitle = "Total", section = "Uso",
                widget = GQGateWidget.KPI)
        long registered() {
            return 42;
        }

        @GQGateMetric(id = "movements.daily", title = "Movimientos por día", widget = GQGateWidget.TIME_SERIES, period = true, order = 1)
        List<GQGatePoint> daily(GQGatePeriod period) {
            return List.of(new GQGatePoint(period.from(), 3), new GQGatePoint(period.to(), 5));
        }

        @GQGateMetric(id = "sales.total", title = "Ventas", widget = GQGateWidget.KPI, unit = GQGateUnit.CURRENCY, currency = "PEN", order = 2)
        java.math.BigDecimal sales() {
            return new java.math.BigDecimal("10.50");
        }
    }

    enum Kind { BANK, WALLET }

    record BankRow(String id, @GQGateColumn(label = "Nombre") String name, @GQGateColumn(label = "Activo") boolean active) {
    }

    record CreateBank(@GQGateField(label = "Nombre") @Size(max = 10) String name,
                      @GQGateField(label = "Tipo") Kind kind,
                      @GQGateField(label = "Desde", required = false) LocalDate since,
                      @GQGateField(label = "Agencias", required = false) Integer branches,
                      @GQGateField(label = "Apertura", required = false) java.time.Instant openedAt) {
    }

    record Rename(@GQGateField(label = "Nombre") String name) {
    }

    @Component
    @GQGateResource(id = "banks", title = "Bancos")
    static class Banks {
        final List<String> calls = new CopyOnWriteArrayList<>();
        final List<BankRow> rows = new CopyOnWriteArrayList<>(List.of(new BankRow("b1", "BCP", true), new BankRow("b2", "BBVA", true)));

        @GQGateList(row = BankRow.class, searchable = true)
        GQGatePage<BankRow> list(GQGateQuery query) {
            var filtered = rows.stream().filter(r -> query.query() == null || r.name().contains(query.query())).toList();
            var page = filtered.stream().skip(query.offset()).limit(query.size()).toList();
            return new GQGatePage<>(page, filtered.size());
        }

        @GQGateAction(id = "create", title = "Agregar banco", scope = GQGateActionScope.COLLECTION)
        GQGateActionResult create(CreateBank input, GQGateOperator operator) {
            if (input.name().equals("Duplicado")) {
                throw new GQGateRejectedException("Ya existe", Map.of("name", "Ya existe un banco con ese nombre"));
            }
            calls.add("create:" + input.name() + ":" + input.kind() + ":" + input.since() + ":" + input.branches() + ":"
                    + input.openedAt() + ":" + operator.id() + ":" + operator.idempotencyKey());
            return new GQGateActionResult("Banco agregado");
        }

        @GQGateAction(id = "rename", title = "Renombrar", order = 1)
        void rename(@GQGateItemId String id, Rename input) {
            if (rows.stream().noneMatch(r -> r.id().equals(id))) {
                throw new GQGateNotFoundException("Bank not found");
            }
            calls.add("rename:" + id + ":" + input.name());
        }

        @GQGateAction(id = "deactivate", title = "Desactivar", danger = true, confirmation = "El banco dejará de ofrecerse", order = 2,
                availableWhen = @GQGateWhen(column = "active", values = "true"))
        String deactivate(@GQGateItemId String id) {
            if (id.equals("b2")) {
                throw new GQGateConflictException("Bank in use");
            }
            calls.add("deactivate:" + id);
            return "Banco desactivado";
        }
    }
}
