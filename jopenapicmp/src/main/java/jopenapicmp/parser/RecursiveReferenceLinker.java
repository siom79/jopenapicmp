package jopenapicmp.parser;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jopenapicmp.JAsyncApiCmpTechnicalException;
import jopenapicmp.JAsyncApiCmpUserException;
import jopenapicmp.model.Model;
import jopenapicmp.model.Reference;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Connects the schemas that are recursive references with the schemas they refer to.
 */
class RecursiveReferenceLinker {
	private final ObjectMapper mapper;
	private final JsonNode rootNode;
	private final Set<String> recursiveReferences;
	private final Map<List<Object>, Model> targets = new HashMap<>();
	private final Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());

	RecursiveReferenceLinker(ObjectMapper mapper, JsonNode rootNode, Set<String> recursiveReferences) {
		this.mapper = mapper;
		this.rootNode = rootNode;
		this.recursiveReferences = recursiveReferences;
	}

	void link(Object value) throws JsonProcessingException {
		if (value instanceof Map) {
			for (Object element : ((Map<?, ?>) value).values()) {
				link(element);
			}
		} else if (value instanceof Collection) {
			for (Object element : (Collection<?>) value) {
				link(element);
			}
		} else if (value instanceof Model && visited.add(value)) {
			if (value instanceof Reference && recursiveReferences.contains(((Reference) value).getRef())) {
				linkReference((Reference) value);
			}
			for (Class<?> c = value.getClass(); c != Object.class; c = c.getSuperclass()) {
				for (Field field : c.getDeclaredFields()) {
					if (!Modifier.isStatic(field.getModifiers()) && !Modifier.isTransient(field.getModifiers())) {
						link(valueOf(field, value));
					}
				}
			}
		}
	}

	private void linkReference(Reference reference) throws JsonProcessingException {
		if (reference instanceof jopenapicmp.model.openapi.Schema) {
			((jopenapicmp.model.openapi.Schema) reference).setTarget(targetOf(reference.getRef(), jopenapicmp.model.openapi.Schema.class));
		} else if (reference instanceof jopenapicmp.model.asyncapi.Schema) {
			((jopenapicmp.model.asyncapi.Schema) reference).setTarget(targetOf(reference.getRef(), jopenapicmp.model.asyncapi.Schema.class));
		} else {
			throw new JAsyncApiCmpUserException("Recursion is only supported for schemas: " + reference.getRef());
		}
	}

	private <T extends Model> T targetOf(String reference, Class<T> type) throws JsonProcessingException {
		List<Object> key = List.of(reference, type);
		Model target = targets.get(key);
		if (target == null) {
			target = mapper.treeToValue(ReferenceResolver.find(rootNode, reference), type);
			targets.put(key, target);
			link(target);
		}
		return type.cast(target);
	}

	private static Object valueOf(Field field, Object model) {
		try {
			field.setAccessible(true);
			return field.get(model);
		} catch (IllegalAccessException e) {
			throw new JAsyncApiCmpTechnicalException("Failed to access field: " + e.getMessage(), e);
		}
	}
}
