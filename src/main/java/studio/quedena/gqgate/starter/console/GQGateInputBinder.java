package studio.quedena.gqgate.starter.console;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.*;
import java.util.Map;
import java.util.UUID;

/**
 * Builds an action input record from already validated field values without Jackson, so the same code runs on
 * Jackson 2 (Spring Boot 3.5) and Jackson 3 (Spring Boot 4). Values arrive as String, Number or Boolean.
 */
final class GQGateInputBinder {
    private GQGateInputBinder() {
    }

    static Object bind(Class<?> recordType, Map<String, Object> values) {
        RecordComponent[] components = recordType.getRecordComponents();
        Class<?>[] types = new Class<?>[components.length];
        Object[] arguments = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            types[i] = components[i].getType();
            arguments[i] = convert(values.get(components[i].getName()), types[i]);
        }
        try {
            Constructor<?> constructor = recordType.getDeclaredConstructor(types);
            constructor.trySetAccessible();
            return constructor.newInstance(arguments);
        } catch (InvocationTargetException ex) {
            if (ex.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException(ex.getCause());
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot build " + recordType.getName(), ex);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Object convert(Object value, Class<?> type) {
        if (value == null) {
            return type.isPrimitive() ? defaultPrimitive(type) : null;
        }
        if (type == String.class) return value.toString();
        if (type == UUID.class) return UUID.fromString(value.toString());
        if (type.isEnum()) return Enum.valueOf((Class<Enum>) type, value.toString());
        if (type == boolean.class || type == Boolean.class) return value;
        if (type == LocalDate.class) return LocalDate.parse(value.toString());
        if (type == OffsetDateTime.class) return OffsetDateTime.parse(value.toString());
        if (type == Instant.class) return OffsetDateTime.parse(value.toString()).toInstant();
        if (type == ZonedDateTime.class) return OffsetDateTime.parse(value.toString()).toZonedDateTime();
        if (type == LocalDateTime.class) return OffsetDateTime.parse(value.toString()).toLocalDateTime();
        BigDecimal number = new BigDecimal(value.toString());
        if (type == int.class || type == Integer.class) return number.intValueExact();
        if (type == long.class || type == Long.class) return number.longValueExact();
        if (type == short.class || type == Short.class) return number.shortValueExact();
        if (type == double.class || type == Double.class) return number.doubleValue();
        if (type == float.class || type == Float.class) return number.floatValue();
        if (type == BigDecimal.class) return number;
        if (type == BigInteger.class) return number.toBigIntegerExact();
        throw new IllegalStateException("Unsupported field type " + type.getName());
    }

    private static Object defaultPrimitive(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == double.class) return 0d;
        if (type == float.class) return 0f;
        if (type == long.class) return 0L;
        if (type == short.class) return (short) 0;
        return 0;
    }
}
