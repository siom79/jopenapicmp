package jopenapicmp.output.html;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import jopenapicmp.JAsyncApiCmpTechnicalException;
import jopenapicmp.model.BooleanSchema;
import jopenapicmp.model.Model;
import jopenapicmp.model.openapi.Callback;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Converts parts of a specification to lines similar to YAML.
 */
final class ModelLines {
	private static final String INDENT = "  ";

	private ModelLines() {
	}

	/** The name of the attribute as it is written in the specification. */
	static String nameOf(Field field) {
		JsonProperty jsonProperty = field.getAnnotation(JsonProperty.class);
		return jsonProperty != null && !jsonProperty.value().isEmpty() ? jsonProperty.value() : field.getName();
	}

	/** All fields of the model including the inherited ones. */
	static List<Field> fieldsOf(Class<?> type) {
		List<Field> fields = new ArrayList<>();
		for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
			for (Field field : c.getDeclaredFields()) {
				if (!Modifier.isStatic(field.getModifiers()) && !Modifier.isTransient(field.getModifiers()) && !field.isSynthetic()) {
					fields.add(field);
				}
			}
		}
		return fields;
	}

	static Object valueOf(Field field, Object model) {
		try {
			field.setAccessible(true);
			return field.get(model);
		} catch (IllegalAccessException e) {
			throw new JAsyncApiCmpTechnicalException("Failed to access field: " + e.getMessage(), e);
		}
	}

	static List<String> of(String key, Object value) {
		List<String> lines = new ArrayList<>();
		append(lines, "", key, value);
		return lines;
	}

	private static void append(List<String> lines, String indent, String key, Object value) {
		Object plain = toPlain(value);
		if (plain instanceof Map) {
			lines.add(indent + key + ":" + (((Map<?, ?>) plain).isEmpty() ? " {}" : ""));
			((Map<?, ?>) plain).forEach((k, v) -> append(lines, indent + INDENT, String.valueOf(k), v));
		} else if (plain instanceof Collection) {
			lines.add(indent + key + ":" + (((Collection<?>) plain).isEmpty() ? " []" : ""));
			for (Object element : (Collection<?>) plain) {
				appendElement(lines, indent + INDENT, element);
			}
		} else {
			lines.add(indent + key + ": " + plain);
		}
	}

	private static void appendElement(List<String> lines, String indent, Object element) {
		Object plain = toPlain(element);
		if (plain instanceof Map && !((Map<?, ?>) plain).isEmpty()) {
			List<String> nested = new ArrayList<>();
			((Map<?, ?>) plain).forEach((k, v) -> append(nested, "", String.valueOf(k), v));
			for (int i = 0; i < nested.size(); i++) {
				lines.add(indent + (i == 0 ? "- " : INDENT) + nested.get(i));
			}
		} else {
			lines.add(indent + "- " + (plain instanceof Map ? "{}" : plain));
		}
	}

	private static Object toPlain(Object value) {
		String booleanSchema = BooleanSchema.of(value);
		if (booleanSchema != null) {
			return booleanSchema;
		}
		return value instanceof Model ? toMap((Model) value) : value;
	}

	private static Map<String, Object> toMap(Model model) {
		Map<String, Object> map = new LinkedHashMap<>();
		for (Field field : fieldsOf(model.getClass())) {
			Object value = valueOf(field, model);
			if ("ref".equals(field.getName()) && value instanceof String && !((String) value).isEmpty()) {
				// the referenced content is part of the components
				return Collections.singletonMap(nameOf(field), value);
			}
			if (model instanceof Callback && value instanceof Map) {
				// the entries are the attributes of the callback
				((Map<?, ?>) value).forEach((expression, pathItem) -> map.put(String.valueOf(expression), pathItem));
			} else if (isPresent(value)) {
				map.put(nameOf(field), value instanceof Map ? new TreeMap<>((Map<?, ?>) value) : value);
			}
		}
		return map;
	}

	private static boolean isPresent(Object value) {
		return !(value == null || value instanceof JsonNode || Boolean.FALSE.equals(value)
			|| value instanceof Map && ((Map<?, ?>) value).isEmpty()
			|| value instanceof Collection && ((Collection<?>) value).isEmpty());
	}
}
