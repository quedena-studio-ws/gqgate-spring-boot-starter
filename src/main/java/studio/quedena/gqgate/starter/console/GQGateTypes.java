package studio.quedena.gqgate.starter.console;

import studio.quedena.gqgate.starter.model.GQGateColumnType;
import studio.quedena.gqgate.starter.model.GQGateFieldType;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.*;
import java.util.UUID;

/** Infers contract types from Java types. */
final class GQGateTypes {
    private GQGateTypes() {
    }

    static boolean isNumber(Class<?> type) {
        return Number.class.isAssignableFrom(type) || type == int.class || type == long.class || type == double.class
                || type == float.class || type == short.class || type == BigDecimal.class || type == BigInteger.class;
    }

    static boolean isBoolean(Class<?> type) {
        return type == Boolean.class || type == boolean.class;
    }

    static boolean isDate(Class<?> type) {
        return type == LocalDate.class;
    }

    static boolean isDateTime(Class<?> type) {
        return type == Instant.class || type == OffsetDateTime.class || type == ZonedDateTime.class
                || type == LocalDateTime.class;
    }

    static boolean isText(Class<?> type) {
        return type == String.class || type == UUID.class || CharSequence.class.isAssignableFrom(type);
    }

    static GQGateColumnType column(Class<?> type, GQGateColumnType declared, String where) {
        if (declared != GQGateColumnType.AUTO) {
            return declared;
        }
        if (isNumber(type)) return GQGateColumnType.NUMBER;
        if (isBoolean(type)) return GQGateColumnType.BOOLEAN;
        if (isDate(type)) return GQGateColumnType.DATE;
        if (isDateTime(type)) return GQGateColumnType.DATETIME;
        if (isText(type) || type.isEnum()) return GQGateColumnType.TEXT;
        throw new IllegalStateException(where + ": cannot infer a column type for " + type.getName());
    }

    static GQGateFieldType field(Class<?> type, GQGateFieldType declared, boolean hasOptions, String where) {
        GQGateFieldType inferred;
        if (type.isEnum() || hasOptions && type == String.class) inferred = GQGateFieldType.ENUM;
        else if (isNumber(type)) inferred = GQGateFieldType.NUMBER;
        else if (isBoolean(type)) inferred = GQGateFieldType.BOOLEAN;
        else if (isDate(type)) inferred = GQGateFieldType.DATE;
        else if (isDateTime(type)) inferred = GQGateFieldType.DATETIME;
        else if (isText(type)) inferred = GQGateFieldType.TEXT;
        else throw new IllegalStateException(where + ": cannot infer a field type for " + type.getName());
        if (declared != GQGateFieldType.AUTO && declared != inferred
                && !(declared == GQGateFieldType.TEXT && inferred == GQGateFieldType.ENUM && type == String.class)) {
            throw new IllegalStateException(where + ": declared type " + declared + " does not match " + type.getName());
        }
        return declared == GQGateFieldType.AUTO ? inferred : declared;
    }
}
