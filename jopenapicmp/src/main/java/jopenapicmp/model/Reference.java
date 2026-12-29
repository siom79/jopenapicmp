package jopenapicmp.model;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

public interface Reference {
    String getRef();

	/**
	 * The parser replaces references by the content they refer to. This is not possible for recursive references: such an
	 * element has no content of its own but knows its target.
	 *
	 * @return the referenced element or null if this element is not a recursive reference
	 */
	default Model getTarget() {
		return null;
	}

	/** Returns the element that has the content of the given one, i.e. follows recursive references. */
	static Object contentOf(Object element) {
		Object content = element;
		Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());
		while (content instanceof Reference && ((Reference) content).getTarget() != null && visited.add(content)) {
			content = ((Reference) content).getTarget();
		}
		return content;
	}
}
