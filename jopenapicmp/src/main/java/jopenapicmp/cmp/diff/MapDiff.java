package jopenapicmp.cmp.diff;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.HasCompatibilityChanges;
import jopenapicmp.model.Model;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Getter
@Setter
@ToString
public class MapDiff implements DiffModel {
    private Map<String, MapDiffEntry> mapDiffEntries = new HashMap<>();
    private Map<String, Model> oldValue;
    private Map<String, Model> newValue;
    private ChangeStatus changeStatus = ChangeStatus.UNCHANGED;

    @Getter
    @Setter
    @ToString
    public static class MapDiffEntry implements DiffModel, HasCompatibilityChanges {
        private Model oldValue;
        private Model newValue;
        /** null if the values of the map are plain values, see {@link #stringDiff} */
        private ObjectDiff objectDiff;
        /** null if the values of the map are models, see {@link #objectDiff} */
        private StringDiff stringDiff;
        private ChangeStatus changeStatus = ChangeStatus.UNCHANGED;
		private List<ApiCompatibilityChange> apiCompatibilityChanges = new ArrayList<>();

		public void addCompatibilityChange(ApiCompatibilityChange apiCompatibilityChange) {
			this.apiCompatibilityChanges.add(apiCompatibilityChange);
		}
	}

	private interface EntryComparator {
		MapDiffEntry compare(String key, Object oldEntry, Object newEntry);
	}

    public static MapDiff compare(Map<String, Model> oldValue, Map<String, Model> newValue) {
        return compare(oldValue, newValue, new ComparisonContext());
    }

	static MapDiff compare(Map<String, Model> oldValue, Map<String, Model> newValue, ComparisonContext context) {
		return compare(oldValue, newValue, Collections.emptyMap(), (key, oldEntry, newEntry) -> compareEntry(oldEntry, newEntry, context));
	}

	/** The key of a path whose parameters have been renamed is the new path. */
	static MapDiff comparePaths(Map<String, Model> oldValue, Map<String, Model> newValue, ComparisonContext context) {
		Map<String, String> renamedPaths = oldValue == null || newValue == null ? Collections.emptyMap()
			: PathMatcher.findRenamedPaths(oldValue.keySet(), newValue.keySet());
		Map<String, String> oldPaths = new HashMap<>();
		renamedPaths.forEach((oldPath, newPath) -> oldPaths.put(newPath, oldPath));
		return compare(oldValue, newValue, renamedPaths, (path, oldEntry, newEntry) -> {
			context.setRenamedPathParameters(PathMatcher.findRenamedParameters(oldPaths.getOrDefault(path, path), path));
			MapDiffEntry entry = compareEntry(oldEntry, newEntry, context);
			context.setRenamedPathParameters(Collections.emptyMap());
			return entry;
		});
	}

	/** A schema that refers to itself is not compared again at the place of the reference. */
	static MapDiff compareSchemaComponents(Map<String, Model> oldValue, Map<String, Model> newValue, ComparisonContext context) {
		return compare(oldValue, newValue, Collections.emptyMap(), (key, oldEntry, newEntry) -> {
			String reference = "#/components/schemas/" + key.replace("~", "~0").replace("/", "~1");
			context.enterComponent(reference);
			MapDiffEntry entry = compareEntry(oldEntry, newEntry, context);
			context.leave(() -> entry.getObjectDiff().hasChanges(false));
			return entry;
		});
	}

	/** @param renamedKeys the new keys by the old keys */
    private static MapDiff compare(Map<String, Model> oldValue, Map<String, Model> newValue, Map<String, String> renamedKeys, EntryComparator comparator) {
        MapDiff mapDiff = new MapDiff();
        mapDiff.setOldValue(oldValue);
        mapDiff.setNewValue(newValue);
        if (oldValue == null && newValue != null) {
            mapDiff.setChangeStatus(ChangeStatus.ADDED);
        } else if (oldValue != null && newValue == null) {
            mapDiff.setChangeStatus(ChangeStatus.REMOVED);
        }
        // the values are not necessarily models, e.g. the scopes of an OAuth flow are strings
        Map<String, Object> oldMap = new LinkedHashMap<>();
        if (oldValue != null) {
            ((Map<String, ?>) oldValue).forEach((key, value) -> oldMap.put(renamedKeys.getOrDefault(key, key), value));
        }
        Map<String, ?> newMap = newValue == null ? Collections.emptyMap() : newValue;
        Set<String> keys = new LinkedHashSet<>(oldMap.keySet());
        keys.addAll(newMap.keySet());
        for (String key : keys) {
            Object oldEntry = oldMap.get(key);
            Object newEntry = newMap.get(key);
            if (oldEntry != null || newEntry != null) {
                mapDiff.mapDiffEntries.put(key, comparator.compare(key, oldEntry, newEntry));
            }
        }
        return mapDiff;
    }

    private static MapDiffEntry compareEntry(Object oldEntry, Object newEntry, ComparisonContext context) {
        MapDiffEntry mapDiffEntry = new MapDiffEntry();
        if (oldEntry == null) {
            mapDiffEntry.setChangeStatus(ChangeStatus.ADDED);
        } else if (newEntry == null) {
            mapDiffEntry.setChangeStatus(ChangeStatus.REMOVED);
        }
        Object entry = oldEntry != null ? oldEntry : newEntry;
        if (entry instanceof Model) {
            mapDiffEntry.setOldValue((Model) oldEntry);
            mapDiffEntry.setNewValue((Model) newEntry);
            mapDiffEntry.setObjectDiff(ObjectDiff.compare(((Model) entry).getClass(), oldEntry, newEntry, context));
        } else {
            StringDiff stringDiff = StringDiff.compare(null, null, Objects.toString(oldEntry, null), Objects.toString(newEntry, null));
            mapDiffEntry.setStringDiff(stringDiff);
            mapDiffEntry.setChangeStatus(stringDiff.getChangeStatus());
        }
        return mapDiffEntry;
    }

	/** Returns whether any of the entries differs. */
	boolean hasChanges(boolean withRecursion) {
		return changeStatus != ChangeStatus.UNCHANGED || mapDiffEntries.values().stream().anyMatch(entry ->
			entry.getChangeStatus() != ChangeStatus.UNCHANGED || entry.getObjectDiff() != null && entry.getObjectDiff().hasChangesAsPart(withRecursion));
	}

    public boolean isEmpty() {
        return this.mapDiffEntries.isEmpty();
    }
}
