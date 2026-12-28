package jopenapicmp.parser;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.*;

/**
 * Replaces references by the content they refer to. References that are part of a recursion are not replaced, as the
 * result would be infinite, see {@link #getRecursiveReferences()}.
 */
public class ReferenceResolver {
	private final Set<JsonNode> resolvedNodes = Collections.newSetFromMap(new IdentityHashMap<>());
	private Set<String> recursiveReferences = Collections.emptySet();

    public JsonNode resolveRefs(JsonNode rootNode) {
        return resolveRefs(new Documents(rootNode));
    }

    JsonNode resolveRefs(Documents documents) {
        recursiveReferences = findRecursiveReferences(documents);
        resolveRefsRecursive(documents, documents.getRootNode());
        // the targets of recursive references are not necessarily part of the specification itself
        for (String reference : recursiveReferences) {
            resolveRefsRecursive(documents, documents.find(reference));
        }
        return documents.getRootNode();
    }

	/** The references that have not been replaced because their target contains, possibly indirectly, the reference itself. */
	public Set<String> getRecursiveReferences() {
		return recursiveReferences;
	}

    private void resolveRefsRecursive(Documents documents, JsonNode jsonNode) {
        if (!jsonNode.isContainerNode() || !resolvedNodes.add(jsonNode)) {
            return;
        }
        String reference = Documents.referenceOf(jsonNode);
        if (reference != null && !recursiveReferences.contains(reference)) {
            JsonNode target = documents.find(reference);
            resolveRefsRecursive(documents, target);
            incorporateResolved((ObjectNode) jsonNode, target);
        }
        for (JsonNode child : jsonNode) {
            resolveRefsRecursive(documents, child);
        }
    }

	private static Set<String> findRecursiveReferences(Documents documents) {
		// the references within the target of each reference
		Map<String, Set<String>> dependencies = new HashMap<>();
		Deque<String> pending = new ArrayDeque<>(collectReferences(documents.getRootNode(), new LinkedHashSet<>()));
		while (!pending.isEmpty()) {
			String reference = pending.pop();
			if (!dependencies.containsKey(reference)) {
				Set<String> references = collectReferences(documents.find(reference), new LinkedHashSet<>());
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
		String reference = Documents.referenceOf(node);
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

	private static void incorporateResolved(ObjectNode jsonNode, JsonNode resolved) {
        if (resolved.isObject()) {
            jsonNode.setAll((ObjectNode) resolved);
        }
    }
}
