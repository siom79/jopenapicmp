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

    public static MapDiff compare(Map<String, Model> oldValue, Map<String, Model> newValue) {
        MapDiff mapDiff = new MapDiff();
        mapDiff.setOldValue(oldValue);
        mapDiff.setNewValue(newValue);
        if (oldValue == null && newValue != null) {
            mapDiff.setChangeStatus(ChangeStatus.ADDED);
        } else if (oldValue != null && newValue == null) {
            mapDiff.setChangeStatus(ChangeStatus.REMOVED);
        }
        // the values are not necessarily models, e.g. the scopes of an OAuth flow are strings
        Map<String, ?> oldMap = oldValue == null ? Collections.emptyMap() : oldValue;
        Map<String, ?> newMap = newValue == null ? Collections.emptyMap() : newValue;
        Set<String> keys = new LinkedHashSet<>(oldMap.keySet());
        keys.addAll(newMap.keySet());
        for (String key : keys) {
            Object oldEntry = oldMap.get(key);
            Object newEntry = newMap.get(key);
            if (oldEntry != null || newEntry != null) {
                mapDiff.mapDiffEntries.put(key, compareEntry(oldEntry, newEntry));
            }
        }
        return mapDiff;
    }

    private static MapDiffEntry compareEntry(Object oldEntry, Object newEntry) {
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
            mapDiffEntry.setObjectDiff(ObjectDiff.compare(((Model) entry).getClass(), oldEntry, newEntry));
        } else {
            StringDiff stringDiff = StringDiff.compare(null, null, Objects.toString(oldEntry, null), Objects.toString(newEntry, null));
            mapDiffEntry.setStringDiff(stringDiff);
            mapDiffEntry.setChangeStatus(stringDiff.getChangeStatus());
        }
        return mapDiffEntry;
    }

    public boolean isEmpty() {
        return this.mapDiffEntries.isEmpty();
    }
}
