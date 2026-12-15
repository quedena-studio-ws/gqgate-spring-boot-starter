package studio.quedena.gqgate.starter.console;

import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.util.ClassUtils;
import studio.quedena.gqgate.starter.annotation.*;
import studio.quedena.gqgate.starter.model.*;

import java.lang.reflect.*;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Discovers {@link GQGateMetric}, {@link GQGateResource}, {@link GQGateList} and {@link GQGateAction} declarations
 * once the context is ready and fails startup on any declaration outside the contract.
 */
public class GQGateConsoleRegistry implements SmartInitializingSingleton {

    static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9._-]{0,63}");
    static final Pattern COMPONENT = Pattern.compile("[a-zA-Z][a-zA-Z0-9_]{0,63}");

    private final ListableBeanFactory beanFactory;
    private final Map<String, MetricBinding> metrics = new LinkedHashMap<>();
    private final Map<String, ResourceBinding> resources = new LinkedHashMap<>();
    private volatile GQGateCatalog.Catalog catalog = new GQGateCatalog.Catalog("2", List.of(), List.of());

    public GQGateConsoleRegistry(ListableBeanFactory beanFactory) {
        this.beanFactory = beanFactory;
    }

    record MetricBinding(GQGateCatalog.Metric descriptor, Object bean, Method method, int order) {
    }

    record ColumnBinding(GQGateCatalog.Column descriptor, Method accessor) {
    }

    record FieldBinding(GQGateCatalog.Field descriptor, Class<?> javaType) {
    }

    enum ParameterKind { INPUT, ITEM_ID, OPERATOR }

    record ActionBinding(GQGateCatalog.Action descriptor, Method method, Class<?> inputType,
                         List<FieldBinding> fields, List<ParameterKind> parameters, int order) {
    }

    record ResourceBinding(GQGateCatalog.Resource descriptor, Object bean, Method list, Method idAccessor,
                           List<ColumnBinding> columns, Map<String, ActionBinding> actions, int order) {
    }

    @Override
    public void afterSingletonsInstantiated() {
        List<MetricBinding> foundMetrics = new ArrayList<>();
        List<ResourceBinding> foundResources = new ArrayList<>();
        for (String name : beanFactory.getBeanDefinitionNames()) {
            if (name.startsWith("scopedTarget.") || !isSingleton(name)) {
                continue;
            }
            Class<?> type = beanFactory.getType(name, false);
            if (type == null) {
                continue;
            }
            Class<?> userType = ClassUtils.getUserClass(type);
            Map<Method, GQGateMetric> metricMethods = MethodIntrospector.selectMethods(userType,
                    (MethodIntrospector.MetadataLookup<GQGateMetric>) m -> AnnotatedElementUtils.findMergedAnnotation(m, GQGateMetric.class));
            GQGateResource resource = AnnotatedElementUtils.findMergedAnnotation(userType, GQGateResource.class);
            if (metricMethods.isEmpty() && resource == null) {
                continue;
            }
            Object bean = beanFactory.getBean(name);
            metricMethods.forEach((method, annotation) -> foundMetrics.add(metric(bean, method, annotation)));
            if (resource != null) {
                foundResources.add(resource(bean, userType, resource));
            }
        }
        foundMetrics.sort(Comparator.comparingInt(MetricBinding::order).thenComparing(m -> m.descriptor().id()));
        foundResources.sort(Comparator.comparingInt(ResourceBinding::order).thenComparing(r -> r.descriptor().id()));
        for (MetricBinding binding : foundMetrics) {
            if (metrics.putIfAbsent(binding.descriptor().id(), binding) != null) {
                throw new IllegalStateException("Duplicate GQ Gate metric id: " + binding.descriptor().id());
            }
        }
        for (ResourceBinding binding : foundResources) {
            if (resources.putIfAbsent(binding.descriptor().id(), binding) != null) {
                throw new IllegalStateException("Duplicate GQ Gate resource id: " + binding.descriptor().id());
            }
        }
        catalog = new GQGateCatalog.Catalog("2",
                metrics.values().stream().map(MetricBinding::descriptor).toList(),
                resources.values().stream().map(ResourceBinding::descriptor).toList());
    }

    public GQGateCatalog.Catalog catalog() {
        return catalog;
    }

    Optional<MetricBinding> metric(String id) {
        return Optional.ofNullable(metrics.get(id));
    }

    Optional<ResourceBinding> resource(String id) {
        return Optional.ofNullable(resources.get(id));
    }

    private boolean isSingleton(String name) {
        if (beanFactory instanceof ConfigurableListableBeanFactory configurable && configurable.containsBeanDefinition(name)) {
            return configurable.getBeanDefinition(name).isSingleton();
        }
        return beanFactory.isSingleton(name);
    }

    private MetricBinding metric(Object bean, Method method, GQGateMetric annotation) {
        String where = "GQ Gate metric " + annotation.id() + " (" + method + ")";
        requireId(annotation.id(), where);
        requireText(annotation.title(), where + " title");
        Class<?>[] parameters = method.getParameterTypes();
        if (annotation.period()) {
            if (parameters.length != 1 || parameters[0] != GQGatePeriod.class) {
                throw new IllegalStateException(where + ": a period metric takes exactly one GQGatePeriod parameter");
            }
        } else if (parameters.length != 0) {
            throw new IllegalStateException(where + ": a metric without period takes no parameters");
        }
        Class<?> returned = method.getReturnType();
        boolean valid = switch (annotation.widget()) {
            case KPI -> GQGateTypes.isNumber(returned);
            case TIME_SERIES -> List.class.isAssignableFrom(returned) && elementType(method) == GQGatePoint.class;
            case BREAKDOWN -> List.class.isAssignableFrom(returned) && elementType(method) == GQGateSlice.class;
            case TABLE -> returned == GQGateTable.class;
        };
        if (!valid) {
            throw new IllegalStateException(where + ": return type does not match widget " + annotation.widget());
        }
        String currency = blankToNull(annotation.currency());
        if (annotation.unit() == GQGateUnit.CURRENCY) {
            if (currency == null || !currency.matches("[A-Z]{3}")) {
                throw new IllegalStateException(where + ": CURRENCY requires an ISO 4217 code");
            }
        } else if (currency != null) {
            throw new IllegalStateException(where + ": currency is only allowed with unit CURRENCY");
        }
        var descriptor = new GQGateCatalog.Metric(annotation.id(), annotation.title(), blankToNull(annotation.subtitle()),
                blankToNull(annotation.section()), annotation.widget(), annotation.unit(), currency, annotation.period());
        return new MetricBinding(descriptor, bean, invocable(method, bean), annotation.order());
    }

    private ResourceBinding resource(Object bean, Class<?> type, GQGateResource annotation) {
        String where = "GQ Gate resource " + annotation.id() + " (" + type.getName() + ")";
        requireId(annotation.id(), where);
        requireText(annotation.title(), where + " title");
        Map<Method, GQGateList> lists = MethodIntrospector.selectMethods(type,
                (MethodIntrospector.MetadataLookup<GQGateList>) m -> AnnotatedElementUtils.findMergedAnnotation(m, GQGateList.class));
        if (lists.size() != 1) {
            throw new IllegalStateException(where + ": exactly one @GQGateList method is required");
        }
        var listEntry = lists.entrySet().iterator().next();
        Method list = listEntry.getKey();
        GQGateList listAnnotation = listEntry.getValue();
        if (list.getParameterCount() != 1 || list.getParameterTypes()[0] != GQGateQuery.class
                || list.getReturnType() != GQGatePage.class) {
            throw new IllegalStateException(where + ": @GQGateList takes a GQGateQuery and returns a GQGatePage");
        }
        Class<? extends Record> row = listAnnotation.row();
        Method idAccessor = null;
        List<ColumnBinding> columns = new ArrayList<>();
        Set<String> columnIds = new HashSet<>();
        for (RecordComponent component : row.getRecordComponents()) {
            if (component.getName().equals(listAnnotation.idComponent())) {
                idAccessor = accessible(component.getAccessor());
            }
            GQGateColumn column = component.getAnnotation(GQGateColumn.class);
            if (column == null) {
                continue;
            }
            requireComponent(component.getName(), where + " column");
            requireText(column.label(), where + " column " + component.getName() + " label");
            var columnType = GQGateTypes.column(component.getType(), column.type(), where + " column " + component.getName());
            columnIds.add(component.getName());
            columns.add(new ColumnBinding(new GQGateCatalog.Column(component.getName(), column.label(), columnType),
                    accessible(component.getAccessor())));
        }
        if (idAccessor == null) {
            throw new IllegalStateException(where + ": row " + row.getName() + " has no component " + listAnnotation.idComponent());
        }
        if (columns.isEmpty()) {
            throw new IllegalStateException(where + ": row " + row.getName() + " declares no @GQGateColumn");
        }
        Map<Method, GQGateAction> actionMethods = MethodIntrospector.selectMethods(type,
                (MethodIntrospector.MetadataLookup<GQGateAction>) m -> AnnotatedElementUtils.findMergedAnnotation(m, GQGateAction.class));
        List<ActionBinding> actionList = new ArrayList<>();
        actionMethods.forEach((method, action) -> actionList.add(action(bean, method, action, where, columnIds)));
        actionList.sort(Comparator.comparingInt(ActionBinding::order).thenComparing(a -> a.descriptor().id()));
        Map<String, ActionBinding> actions = new LinkedHashMap<>();
        for (ActionBinding action : actionList) {
            if (actions.putIfAbsent(action.descriptor().id(), action) != null) {
                throw new IllegalStateException(where + ": duplicate action id " + action.descriptor().id());
            }
        }
        var descriptor = new GQGateCatalog.Resource(annotation.id(), annotation.title(), blankToNull(annotation.subtitle()),
                listAnnotation.searchable(), columns.stream().map(ColumnBinding::descriptor).toList(),
                actions.values().stream().map(ActionBinding::descriptor).toList());
        return new ResourceBinding(descriptor, bean, invocable(list, bean), idAccessor, List.copyOf(columns),
                actions, annotation.order());
    }

    private ActionBinding action(Object bean, Method method, GQGateAction annotation, String resourceWhere,
                                 Set<String> columnIds) {
        String where = resourceWhere + " action " + annotation.id();
        requireId(annotation.id(), where);
        requireText(annotation.title(), where + " title");
        Class<?> returned = method.getReturnType();
        if (returned != void.class && returned != String.class && returned != GQGateActionResult.class) {
            throw new IllegalStateException(where + ": returns void, String or GQGateActionResult");
        }
        List<ParameterKind> kinds = new ArrayList<>();
        Class<?> inputType = null;
        for (Parameter parameter : method.getParameters()) {
            if (parameter.isAnnotationPresent(GQGateItemId.class)) {
                if (parameter.getType() != String.class || kinds.contains(ParameterKind.ITEM_ID)) {
                    throw new IllegalStateException(where + ": one String @GQGateItemId parameter is allowed");
                }
                kinds.add(ParameterKind.ITEM_ID);
            } else if (parameter.getType() == GQGateOperator.class) {
                kinds.add(ParameterKind.OPERATOR);
            } else if (parameter.getType().isRecord() && inputType == null) {
                inputType = parameter.getType();
                kinds.add(ParameterKind.INPUT);
            } else {
                throw new IllegalStateException(where + ": unsupported parameter " + parameter);
            }
        }
        boolean item = annotation.scope() == GQGateActionScope.ITEM;
        if (item != kinds.contains(ParameterKind.ITEM_ID)) {
            throw new IllegalStateException(where + ": ITEM actions take a @GQGateItemId parameter and COLLECTION actions do not");
        }
        if (annotation.danger() && annotation.confirmation().isBlank()) {
            throw new IllegalStateException(where + ": a dangerous action requires a confirmation text");
        }
        GQGateCatalog.AvailableWhen availableWhen = null;
        GQGateWhen when = annotation.availableWhen();
        if (!when.column().isBlank()) {
            if (!item) {
                throw new IllegalStateException(where + ": availableWhen applies only to ITEM actions");
            }
            if (!columnIds.contains(when.column())) {
                throw new IllegalStateException(where + ": availableWhen column " + when.column() + " is not a declared column");
            }
            if (when.values().length == 0 || Arrays.stream(when.values()).anyMatch(String::isBlank)) {
                throw new IllegalStateException(where + ": availableWhen requires non-blank values");
            }
            availableWhen = new GQGateCatalog.AvailableWhen(when.column(), List.of(when.values()));
        } else if (when.values().length > 0) {
            throw new IllegalStateException(where + ": availableWhen values require a column");
        }
        List<FieldBinding> fields = new ArrayList<>();
        if (inputType != null) {
            for (RecordComponent component : inputType.getRecordComponents()) {
                GQGateField field = component.getAnnotation(GQGateField.class);
                if (field == null) {
                    throw new IllegalStateException(where + ": input component " + component.getName() + " lacks @GQGateField");
                }
                requireComponent(component.getName(), where + " field");
                requireText(field.label(), where + " field " + component.getName() + " label");
                if (component.getType().isPrimitive() && !field.required()) {
                    throw new IllegalStateException(where + " field " + component.getName() + ": optional fields need a wrapper type");
                }
                List<String> options = component.getType().isEnum()
                        ? Arrays.stream(component.getType().getEnumConstants()).map(c -> ((Enum<?>) c).name()).toList()
                        : List.of(field.options());
                var fieldType = GQGateTypes.field(component.getType(), field.type(), !options.isEmpty(),
                        where + " field " + component.getName());
                if (fieldType == GQGateFieldType.ENUM && options.isEmpty()) {
                    throw new IllegalStateException(where + " field " + component.getName() + ": ENUM requires options");
                }
                fields.add(new FieldBinding(new GQGateCatalog.Field(component.getName(), field.label(), fieldType,
                        field.required(), fieldType == GQGateFieldType.ENUM ? options : List.of()), component.getType()));
            }
        }
        var descriptor = new GQGateCatalog.Action(annotation.id(), annotation.title(), annotation.scope(),
                annotation.danger(), blankToNull(annotation.confirmation()), availableWhen,
                fields.stream().map(FieldBinding::descriptor).toList());
        return new ActionBinding(descriptor, invocable(method, bean), inputType, List.copyOf(fields), List.copyOf(kinds),
                annotation.order());
    }

    private static Class<?> elementType(Method method) {
        if (method.getGenericReturnType() instanceof ParameterizedType parameterized
                && parameterized.getActualTypeArguments()[0] instanceof Class<?> element) {
            return element;
        }
        return null;
    }

    private static Method accessible(Method method) {
        method.trySetAccessible();
        return method;
    }

    private static Method invocable(Method method, Object bean) {
        Method invocable = AopUtils.selectInvocableMethod(method, bean.getClass());
        invocable.trySetAccessible();
        return invocable;
    }

    private static void requireId(String id, String where) {
        if (id == null || !ID.matcher(id).matches()) {
            throw new IllegalStateException(where + ": id must match " + ID.pattern());
        }
    }

    private static void requireComponent(String id, String where) {
        if (id == null || !COMPONENT.matcher(id).matches()) {
            throw new IllegalStateException(where + ": id must match " + COMPONENT.pattern());
        }
    }

    private static void requireText(String text, String where) {
        if (text == null || text.isBlank()) {
            throw new IllegalStateException(where + " is required");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
