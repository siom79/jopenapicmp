package jopenapicmp.output.html;

import jopenapicmp.cmp.diff.StringDiff;
import jopenapicmp.model.Api;
import jopenapicmp.model.Model;
import jopenapicmp.model.Reference;
import jopenapicmp.output.html.HtmlReport.Row;
import jopenapicmp.output.html.HtmlReport.Severity;
import jopenapicmp.output.html.HtmlReport.Usage;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Knows where the components are used. References are resolved by the parser, hence the change of a component appears
 * at each place that refers to it.
 */
class ComponentUsages {
	private static final String PREFIX = "#/components/";
	private final Map<List<Object>, List<Usage>> usages = new HashMap<>();
	private final Set<String> references = new HashSet<>();
	private final Set<Object> followed = Collections.newSetFromMap(new IdentityHashMap<>());

	/**
	 * @param apis the compared specifications
	 */
	ComponentUsages(Object... apis) {
		for (Object api : apis) {
			collectReferences(api);
		}
	}

	static String referenceTo(String section, String name) {
		return PREFIX + section + "/" + name;
	}

	/** Returns the reference if both versions refer to the same component, otherwise null. */
	static String sameReference(StringDiff ref) {
		boolean same = ref != null && ref.getNewValue() != null && ref.getNewValue().equals(ref.getOldValue()) && ref.getNewValue().startsWith(PREFIX);
		return same ? decode(ref.getNewValue()) : null;
	}

	void add(String reference, String member, Usage usage) {
		usages.computeIfAbsent(key(reference, member, usage.getRow()), k -> new ArrayList<>()).add(usage);
	}

	/**
	 * @param referable whether the model knows if an element has been a reference
	 */
	Row rate(String reference, Row row, boolean referable) {
		List<Usage> usagesOfRow = usages.getOrDefault(key(reference, row.getMember(), row), Collections.emptyList());
		return row.asComponent(usagesOfRow, referable && !references.contains(reference) ? Severity.NOT_USED : Severity.NOT_RATED);
	}

	private static List<Object> key(String reference, String member, Row row) {
		return List.of(reference, member, row.getNoun(), row.getStatus());
	}

	private static String decode(String reference) {
		return reference.replace("~1", "/").replace("~0", "~");
	}

	private void collectReferences(Object value) {
		if (value instanceof Reference && ((Reference) value).getTarget() != null && followed.add(((Reference) value).getTarget())) {
			collectReferences(((Reference) value).getTarget());
		}
		if (value instanceof Model) {
			for (Field field : ModelLines.fieldsOf(value.getClass())) {
				// references between components do not count, their content is part of the elements that refer to them
				if (!(value instanceof Api && "components".equals(field.getName()))) {
					addReference(ModelLines.nameOf(field), ModelLines.valueOf(field, value));
				}
			}
		} else if (value instanceof Map) {
			((Map<?, ?>) value).forEach((k, v) -> addReference(String.valueOf(k), v));
		} else if (value instanceof Collection) {
			((Collection<?>) value).forEach(this::collectReferences);
		}
	}

	private void addReference(String name, Object value) {
		if ("$ref".equals(name) && value instanceof String) {
			references.add(decode((String) value));
		} else {
			collectReferences(value);
		}
	}
}
