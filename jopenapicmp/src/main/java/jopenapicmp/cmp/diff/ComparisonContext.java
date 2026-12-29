package jopenapicmp.cmp.diff;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * State of a comparison. Each pair of recursive schemas is compared at most once within the outermost recursive schema,
 * hence all their changes are found at each place that uses them, but the result is finite. As the schemas of large
 * specifications often refer to each other, schemas that are known to not lead to any further change are skipped.
 * Pairs that have only been compared within an attribute the compatibility check ignores are compared once more at a place
 * that is rated, otherwise their changes would not be rated at all.
 */
class ComparisonContext {
	private static final List<String> NO_PAIR = Collections.emptyList();
	/** the pairs that have been compared within the current outermost schema at a place that is rated */
	private final Set<List<String>> compared = new HashSet<>();
	/** like {@link #compared} for the places that are not rated */
	private final Set<List<String>> comparedUnrated = new HashSet<>();
	/** number of the current attributes that are not rated */
	private int unrated;
	/** the pairs that are currently compared, beginning with the innermost one */
	private final Deque<List<String>> current = new ArrayDeque<>();
	/** the pairs of recursive schemas used by a pair */
	private final Map<List<String>, Set<List<String>>> usedPairs = new HashMap<>();
	/** whether a pair differs, not considering the content of the pairs it uses */
	private final Map<List<String>, Boolean> changed = new HashMap<>();
	/** number of current pairs that are references, i.e. not components */
	private int references;
	private Map<String, String> renamedPathParameters = Collections.emptyMap();

	/**
	 * Has to be followed by {@link #leave(BooleanSupplier)} if it returns true.
	 *
	 * @param oldReference null if the schema is not a reference
	 * @param newReference null if the schema is not a reference
	 * @return false if the comparison would not find any further change
	 */
	boolean enter(String oldReference, String newReference) {
		if (oldReference == null || newReference == null) {
			references++;
			current.push(NO_PAIR);
			return true;
		}
		List<String> pair = Arrays.asList(oldReference, newReference);
		current.stream().filter(p -> p != NO_PAIR).findFirst()
			.ifPresent(user -> usedPairs.computeIfAbsent(user, k -> new LinkedHashSet<>()).add(pair));
		if (!leadsToChange(pair)) {
			return false;
		}
		references++;
		start(pair);
		return true;
	}

	/** Like {@link #enter(String, String)} for a component that has to be compared in any case. */
	void enterComponent(String reference) {
		start(Arrays.asList(reference, reference));
	}

	private void start(List<String> pair) {
		(unrated > 0 ? comparedUnrated : compared).add(pair);
		current.push(pair);
	}

	/** @param hasChanges returns whether the pair differs, not considering the content of the recursive schemas it uses */
	void leave(BooleanSupplier hasChanges) {
		List<String> pair = current.pop();
		if (pair != NO_PAIR && !changed.containsKey(pair)) {
			changed.put(pair, hasChanges.getAsBoolean());
		}
		references = Math.max(0, references - 1);
		if (current.isEmpty()) {
			compared.clear();
			comparedUnrated.clear();
		}
	}

	/** Has to be called before the content of an attribute is compared that the compatibility check ignores. */
	void enterUnrated() {
		unrated++;
	}

	void leaveUnrated() {
		unrated--;
	}

	private boolean isCompared(List<String> pair) {
		return compared.contains(pair) || unrated > 0 && comparedUnrated.contains(pair);
	}

	/** Returns whether the current element is part of the content of a recursive reference. */
	boolean isWithinReference() {
		return references > 0;
	}

	/** Returns whether a pair that has changes or is still unknown can be reached without using the compared ones. */
	private boolean leadsToChange(List<String> start) {
		Set<List<String>> visited = new HashSet<>();
		Deque<List<String>> pending = new ArrayDeque<>();
		pending.add(start);
		while (!pending.isEmpty()) {
			List<String> pair = pending.pop();
			if (!isCompared(pair) && visited.add(pair)) {
				if (changed.getOrDefault(pair, true)) {
					return true;
				}
				pending.addAll(usedPairs.getOrDefault(pair, Collections.emptySet()));
			}
		}
		return false;
	}

	/** @param renamedPathParameters the new names of the parameters of the current path by their old names */
	void setRenamedPathParameters(Map<String, String> renamedPathParameters) {
		this.renamedPathParameters = renamedPathParameters;
	}

	String newNameOfPathParameter(String oldName) {
		return renamedPathParameters.getOrDefault(oldName, oldName);
	}
}
