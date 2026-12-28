package jopenapicmp.parser;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jopenapicmp.JAsyncApiCmpUserException;

import java.util.*;

/**
 * Replaces references by the content they refer to. References that are part of a recursion are not replaced, as the
 * result would be infinite, see {@link #getRecursiveReferences()}.
 */
public class ReferenceResolver {
	private static final String REF = "$ref";
	private final Set<JsonNode> resolvedNodes = Collections.newSetFromMap(new IdentityHashMap<>());
	private Set<String> recursiveReferences = Collections.emptySet();

    public JsonNode resolveRefs(JsonNode rootNode) {
        recursiveReferences = findRecursiveReferences(rootNode);
        resolveRefsRecursive(rootNode, rootNode);
        return rootNode;
    }

	/** The references that have not been replaced because their target contains, possibly indirectly, the reference itself. */
	public Set<String> getRecursiveReferences() {
		return recursiveReferences;
	}

    private void resolveRefsRecursive(JsonNode rootNode, JsonNode jsonNode) {
        if (!jsonNode.isContainerNode() || !resolvedNodes.add(jsonNode)) {
            return;
        }
        String reference = referenceOf(jsonNode);
        if (reference != null && !recursiveReferences.contains(reference)) {
            JsonNode target = find(rootNode, reference);
            resolveRefsRecursive(rootNode, target);
            incorporateResolved((ObjectNode) jsonNode, target);
        }
        for (JsonNode child : jsonNode) {
            resolveRefsRecursive(rootNode, child);
        }
    }

	private static Set<String> findRecursiveReferences(JsonNode rootNode) {
		// the references within the target of each reference
		Map<String, Set<String>> dependencies = new HashMap<>();
		Deque<String> pending = new ArrayDeque<>(collectReferences(rootNode, new LinkedHashSet<>()));
		while (!pending.isEmpty()) {
			String reference = pending.pop();
			if (!dependencies.containsKey(reference)) {
				Set<String> references = collectReferences(find(rootNode, reference), new LinkedHashSet<>());
				dependencies.put(reference, references);
				pending.addAll(references);
			}
		}
		Set<String> recursive = new HashSet<>();
		for (String reference : dependencies.keySet()) {
			if (isReachable(reference, dependencies)) {
				recursive.add(reference);
			}
		}
		return recursive;
	}

	private static Set<String> collectReferences(JsonNode node, Set<String> references) {
		String reference = referenceOf(node);
		if (reference != null) {
			references.add(reference);
		}
		for (JsonNode child : node) {
			collectReferences(child, references);
		}
		return references;
	}

	/** Returns whether the target of the reference leads to the reference again. */
	private static boolean isReachable(String reference, Map<String, Set<String>> dependencies) {
		Set<String> visited = new HashSet<>();
		Deque<String> pending = new ArrayDeque<>(dependencies.get(reference));
		while (!pending.isEmpty()) {
			String next = pending.pop();
			if (next.equals(reference)) {
				return true;
			}
			if (visited.add(next)) {
				pending.addAll(dependencies.get(next));
			}
		}
		return false;
	}

	private static String referenceOf(JsonNode node) {
		JsonNode reference = node.isObject() ? node.get(REF) : null;
		return reference != null && reference.isTextual() ? reference.textValue() : null;
	}

	static JsonNode find(JsonNode rootNode, String reference) {
		JsonNode target = rootNode.at(removeHash(reference));
		if (target.isMissingNode()) {
			throw new JAsyncApiCmpUserException("Unresolvable reference: " + reference);
		}
		return target;
	}

	private static String removeHash(String jsonPtrExpr) {
		int indexSeparator = jsonPtrExpr.indexOf('#');
		if (indexSeparator >= 0) {
			if (jsonPtrExpr.length() >= (indexSeparator + 2)) {
				jsonPtrExpr = jsonPtrExpr.substring(indexSeparator + 1);
			} else {
				throw new JAsyncApiCmpUserException("Reference too short: " + jsonPtrExpr);
			}
		}
		return jsonPtrExpr;
	}

	private static void incorporateResolved(ObjectNode jsonNode, JsonNode resolved) {
        if (resolved.isObject()) {
            jsonNode.setAll((ObjectNode) resolved);
        }
    }
}
