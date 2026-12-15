package studio.quedena.gqgate.starter.console;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.ConstraintViolation;
import org.springframework.beans.factory.ObjectProvider;
import studio.quedena.gqgate.starter.model.*;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;

/** Executes console metrics, listings and actions declared in the {@link GQGateConsoleRegistry}. */
public class GQGateConsoleService {

    private final GQGateConsoleRegistry registry;
    private final ObjectMapper mapper;
    private final ObjectProvider<jakarta.validation.Validator> validator;

    public GQGateConsoleService(GQGateConsoleRegistry registry, ObjectMapper mapper,
                                ObjectProvider<jakarta.validation.Validator> validator) {
        this.registry = registry;
        this.mapper = mapper;
        this.validator = validator;
    }

    /** Request error answered as 400, optionally with per-field messages. */
    public static class InvalidRequestException extends RuntimeException {
        private final Map<String, String> fieldErrors;

        InvalidRequestException(String message, Map<String, String> fieldErrors) {
            super(message);
            this.fieldErrors = Map.copyOf(fieldErrors);
        }

        public Map<String, String> getFieldErrors() {
            return fieldErrors;
        }
    }

    public Map<String, Object> metric(String metricId, LocalDate from, LocalDate to) {
        var binding = registry.metric(metricId).orElseThrow(() -> new GQGateNotFoundException("Unknown metric"));
        var descriptor = binding.descriptor();
        Object result;
        if (descriptor.period()) {
            if (from == null || to == null) {
                throw new InvalidRequestException("from and to are required for this metric", Map.of());
            }
            if (from.isAfter(to)) {
                throw new InvalidRequestException("from must be on or before to", Map.of());
            }
            result = invoke(binding.method(), binding.bean(), new GQGatePeriod(from, to));
        } else {
            result = invoke(binding.method(), binding.bean());
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("metricId", descriptor.id());
        body.put("widget", descriptor.widget());
        body.put("unit", descriptor.unit());
        body.put("currency", descriptor.currency());
        switch (descriptor.widget()) {
            case KPI -> body.put("value", result);
            case TIME_SERIES -> body.put("points", result == null ? List.of() : result);
            case BREAKDOWN -> body.put("items", result == null ? List.of() : result);
            case TABLE -> {
                GQGateTable table = result == null ? new GQGateTable(List.of(), List.of()) : (GQGateTable) result;
                for (GQGateTableColumn column : table.columns()) {
                    if (column.type() == null || column.type() == GQGateColumnType.AUTO
                            || column.id() == null || !GQGateConsoleRegistry.COMPONENT.matcher(column.id()).matches()) {
                        throw new IllegalStateException("TABLE metric " + descriptor.id() + " has an invalid column");
                    }
                }
                body.put("columns", table.columns());
                body.put("rows", table.rows());
            }
        }
        return body;
    }

    public Map<String, Object> list(String resourceId, String query, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidRequestException("page must be nonnegative and size between 1 and 100", Map.of());
        }
        var binding = registry.resource(resourceId).orElseThrow(() -> new GQGateNotFoundException("Unknown resource"));
        String normalized = binding.descriptor().searchable() && query != null && !query.isBlank() ? query.trim() : null;
        GQGatePage<?> result = (GQGatePage<?>) invoke(binding.list(), binding.bean(), new GQGateQuery(normalized, page, size));
        if (result == null || result.content().size() > size) {
            throw new IllegalStateException("Resource " + resourceId + " returned an invalid page");
        }
        List<Map<String, Object>> content = new ArrayList<>();
        for (Object row : result.content()) {
            Object id = invoke(binding.idAccessor(), row);
            if (id == null) {
                throw new IllegalStateException("Resource " + resourceId + " returned a row without id");
            }
            Map<String, Object> values = new LinkedHashMap<>();
            for (var column : binding.columns()) {
                values.put(column.descriptor().id(), invoke(column.accessor(), row));
            }
            content.add(Map.of("id", String.valueOf(id), "values", values));
        }
        long total = result.totalElements();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", content);
        body.put("page", page);
        body.put("size", size);
        body.put("totalElements", total);
        body.put("totalPages", total / size + (total % size == 0 ? 0 : 1));
        return body;
    }

    public Map<String, Object> act(String resourceId, String actionId, String itemId, JsonNode body, GQGateOperator operator) {
        var resource = registry.resource(resourceId).orElseThrow(() -> new GQGateNotFoundException("Unknown resource"));
        var action = Optional.ofNullable(resource.actions().get(actionId))
                .orElseThrow(() -> new GQGateNotFoundException("Unknown action"));
        boolean item = action.descriptor().scope() == GQGateActionScope.ITEM;
        if (item != (itemId != null)) {
            throw new GQGateNotFoundException("Unknown action");
        }
        Object input = action.inputType() == null ? null : input(action, body);
        Object[] arguments = new Object[action.parameters().size()];
        for (int i = 0; i < arguments.length; i++) {
            arguments[i] = switch (action.parameters().get(i)) {
                case INPUT -> input;
                case ITEM_ID -> itemId;
                case OPERATOR -> operator;
            };
        }
        Object result = invoke(action.method(), resource.bean(), arguments);
        String message = result instanceof GQGateActionResult r ? r.message() : result instanceof String s ? s : null;
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", message == null || message.isBlank() ? "Acción completada" : message);
        return response;
    }

    private Object input(GQGateConsoleRegistry.ActionBinding action, JsonNode body) {
        JsonNode fields = body == null ? null : body.get("fields");
        if (fields == null || fields.isNull()) {
            fields = mapper.createObjectNode();
        }
        if (!fields.isObject()) {
            throw new InvalidRequestException("fields must be an object", Map.of());
        }
        Map<String, String> errors = new LinkedHashMap<>();
        Set<String> declared = new HashSet<>();
        ObjectNode accepted = mapper.createObjectNode();
        for (var field : action.fields()) {
            var descriptor = field.descriptor();
            declared.add(descriptor.id());
            JsonNode value = fields.get(descriptor.id());
            boolean empty = value == null || value.isNull() || value.isTextual() && value.textValue().isBlank();
            if (empty) {
                if (descriptor.required()) {
                    errors.put(descriptor.id(), "Este campo es obligatorio");
                }
                continue;
            }
            String error = typeError(descriptor, value);
            if (error != null) {
                errors.put(descriptor.id(), error);
                continue;
            }
            accepted.set(descriptor.id(), value.isTextual() ? mapper.getNodeFactory().textNode(value.textValue().trim()) : value);
        }
        fields.fieldNames().forEachRemaining(name -> {
            if (!declared.contains(name)) {
                errors.put(name, "Campo no declarado");
            }
        });
        if (!errors.isEmpty()) {
            throw new InvalidRequestException("Invalid action fields", errors);
        }
        Object input;
        try {
            input = mapper.treeToValue(accepted, action.inputType());
        } catch (Exception ex) {
            throw new InvalidRequestException("Invalid action fields", Map.of());
        }
        jakarta.validation.Validator available = validator.getIfAvailable();
        if (available != null) {
            for (ConstraintViolation<Object> violation : available.validate(input)) {
                errors.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage());
            }
            if (!errors.isEmpty()) {
                throw new InvalidRequestException("Invalid action fields", errors);
            }
        }
        return input;
    }

    private static String typeError(GQGateCatalog.Field field, JsonNode value) {
        try {
            return switch (field.type()) {
                case TEXT -> value.isTextual() && value.textValue().length() <= 2000 ? null : "Debe ser un texto";
                case NUMBER -> value.isNumber() ? null : "Debe ser un número";
                case BOOLEAN -> value.isBoolean() ? null : "Debe ser verdadero o falso";
                case DATE -> {
                    if (!value.isTextual()) yield "Debe ser una fecha";
                    LocalDate.parse(value.textValue());
                    yield null;
                }
                case DATETIME -> {
                    if (!value.isTextual()) yield "Debe ser una fecha y hora";
                    OffsetDateTime.parse(value.textValue());
                    yield null;
                }
                case ENUM -> value.isTextual() && field.options().contains(value.textValue()) ? null : "Opción no válida";
                case AUTO -> "Tipo no válido";
            };
        } catch (DateTimeParseException ex) {
            return field.type() == studio.quedena.gqgate.starter.model.GQGateFieldType.DATE
                    ? "Debe ser una fecha" : "Debe ser una fecha y hora";
        }
    }

    private static Object invoke(Method method, Object target, Object... arguments) {
        try {
            return method.invoke(target, arguments);
        } catch (InvocationTargetException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException(cause);
        } catch (IllegalAccessException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
