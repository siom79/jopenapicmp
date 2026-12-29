package jopenapicmp.cmp;

import jopenapicmp.cmp.compat.ChannelCompatibilityCheck;
import jopenapicmp.cmp.compat.HasCompatibilityChanges;
import jopenapicmp.cmp.compat.PathCompatibilityCheck;
import jopenapicmp.cmp.diff.ListDiff;
import jopenapicmp.cmp.diff.MapDiff;
import jopenapicmp.cmp.diff.ObjectDiff;

import java.util.EnumSet;
import java.util.Set;

public class ApiCompatibilityCheck {

	public ObjectDiff check(ObjectDiff objectDiff) {
		ChannelCompatibilityCheck.check(objectDiff);
		PathCompatibilityCheck.check(objectDiff);
		return objectDiff;
	}

	/**
	 * Returns the changes that break existing clients.
	 *
	 * @param objectDiff the result of {@link #check(ObjectDiff)}
	 */
	public static Set<ApiCompatibilityChange> findBackwardIncompatibleChanges(ObjectDiff objectDiff) {
		Set<ApiCompatibilityChange> changes = findChanges(objectDiff);
		changes.removeIf(ApiCompatibilityChange::isBackwardCompatible);
		return changes;
	}

	/** Returns the changes of the object and all its parts. */
	public static Set<ApiCompatibilityChange> findChanges(ObjectDiff objectDiff) {
		Set<ApiCompatibilityChange> changes = EnumSet.noneOf(ApiCompatibilityChange.class);
		collect(objectDiff, changes);
		return changes;
	}

	private static void collect(ObjectDiff objectDiff, Set<ApiCompatibilityChange> changes) {
		if (objectDiff == null) {
			return;
		}
		add(objectDiff, changes);
		objectDiff.getStringDiffs().values().forEach(diff -> add(diff, changes));
		objectDiff.getIntegerDiffs().values().forEach(diff -> add(diff, changes));
		objectDiff.getNumberDiffs().values().forEach(diff -> add(diff, changes));
		objectDiff.getBooleanDiffs().values().forEach(diff -> add(diff, changes));
		objectDiff.getObjectDiffs().values().forEach(diff -> collect(diff, changes));
		for (MapDiff mapDiff : objectDiff.getMapDiffs().values()) {
			for (MapDiff.MapDiffEntry entry : mapDiff.getMapDiffEntries().values()) {
				add(entry, changes);
				collect(entry.getObjectDiff(), changes);
			}
		}
		for (ListDiff listDiff : objectDiff.getListDiffs().values()) {
			add(listDiff, changes);
			for (ListDiff.ListDiffEntry<?> entry : listDiff.getListDiffsEntries()) {
				add(entry, changes);
				collect(entry.getObjectDiff(), changes);
			}
		}
	}

	private static void add(HasCompatibilityChanges diff, Set<ApiCompatibilityChange> changes) {
		changes.addAll(diff.getApiCompatibilityChanges());
	}
}
