package jopenapicmp.cmp.diff;

import jopenapicmp.JAsyncApiCmpUserException;
import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.HasCompatibilityChanges;
import jopenapicmp.model.Model;
import jopenapicmp.model.Reference;
import jopenapicmp.model.openapi.OpenApi;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Getter
@Setter
@ToString
public class ObjectDiff implements DiffModel, HasCompatibilityChanges {
    /** the elements of these lists are alternatives, hence different references must not be compared with each other */
    private static final Set<String> ALTERNATIVES = Set.of("oneOf", "anyOf");

    /** attributes of a schema whose content is not considered by the compatibility check */
    private static final Set<String> UNRATED = Set.of("not", "patternProperties");

    private Class<? extends Model> type;
    private Model oldValue;
    private Model newValue;
    private ChangeStatus changeStatus = ChangeStatus.UNCHANGED;

    private Map<String, StringDiff> stringDiffs = new HashMap<>();
    private Map<String, ObjectDiff> objectDiffs = new HashMap<>();
    private Map<String, MapDiff> mapDiffs = new HashMap<>();
    private Map<String, ListDiff> listDiffs = new HashMap<>();
	private Map<String, IntegerDiff> integerDiffs = new HashMap<>();
	private Map<String, NumberDiff> numberDiffs = new HashMap<>();
	private Map<String, BooleanDiff> booleanDiffs = new HashMap<>();
	private List<ApiCompatibilityChange> apiCompatibilityChanges = new ArrayList<>();

    public ObjectDiff(Class<? extends Model> type) {
        this.type = type;
    }

    public static ObjectDiff compare(Class<? extends Model> objType, Object oldObj, Object newObj) {
        return compare(objType, oldObj, newObj, new ComparisonContext());
    }

    static ObjectDiff compare(Class<? extends Model> objType, Object oldObj, Object newObj, ComparisonContext context) {
        try {
            ObjectDiff objectDiff = new ObjectDiff(objType);
            objectDiff.setOldValue((Model) oldObj);
            objectDiff.setNewValue((Model) newObj);
            if (oldObj == null && newObj == null) {
                objectDiff.setChangeStatus(ChangeStatus.UNCHANGED);
            } else if (oldObj == null) {
                objectDiff.setChangeStatus(ChangeStatus.ADDED);
            } else if (newObj == null) {
                objectDiff.setChangeStatus(ChangeStatus.REMOVED);
            } else {
                compareContent(objType, oldObj, newObj, objectDiff, context);
                if (context.isWithinReference() && !objectDiff.hasChanges(true)) {
                    objectDiff.removeUnchangedAttributes();
                }
            }
            return objectDiff;
        } catch (IllegalAccessException e) {
            throw new JAsyncApiCmpUserException("Failed to access field: " + e.getMessage(), e);
        }
    }

	private static void compareContent(Class<? extends Model> objType, Object oldObj, Object newObj, ObjectDiff objectDiff, ComparisonContext context) throws IllegalAccessException {
		Object oldContent = Reference.contentOf(oldObj);
		Object newContent = Reference.contentOf(newObj);
		if (oldContent == oldObj && newContent == newObj) {
			compareFields(objType, oldObj, newObj, objectDiff, context);
			return;
		}
		String oldRef = ((Reference) oldObj).getRef();
		String newRef = ((Reference) newObj).getRef();
		if (context.enter(oldRef, newRef)) {
			compareFields(objType, oldContent, newContent, objectDiff, context);
			context.leave(() -> objectDiff.hasChanges(false));
		}
		// the content may be a reference itself
		objectDiff.stringDiffs.put("ref", StringDiff.compare((Model) oldObj, (Model) newObj, oldRef, newRef));
	}

	/** Saves memory: the attributes of a recursive schema are only of interest if they differ. */
	private void removeUnchangedAttributes() {
		StringDiff ref = stringDiffs.get("ref");
		stringDiffs = ref == null ? Collections.emptyMap() : Collections.singletonMap("ref", ref);
		objectDiffs = Collections.emptyMap();
		mapDiffs = Collections.emptyMap();
		listDiffs = Collections.emptyMap();
		integerDiffs = Collections.emptyMap();
		numberDiffs = Collections.emptyMap();
		booleanDiffs = Collections.emptyMap();
	}

	/** @param withRecursion false if the content of recursive schemas used by the objects should not be considered */
	boolean hasChanges(boolean withRecursion) {
		return changeStatus != ChangeStatus.UNCHANGED
			|| stringDiffs.values().stream().anyMatch(diff -> diff.getChangeStatus() != ChangeStatus.UNCHANGED)
			|| integerDiffs.values().stream().anyMatch(diff -> diff.getChangeStatus() != ChangeStatus.UNCHANGED)
			|| numberDiffs.values().stream().anyMatch(diff -> diff.getChangeStatus() != ChangeStatus.UNCHANGED)
			|| booleanDiffs.values().stream().anyMatch(diff -> diff.getChangeStatus() != ChangeStatus.UNCHANGED)
			|| objectDiffs.values().stream().anyMatch(diff -> diff.hasChangesAsPart(withRecursion))
			|| mapDiffs.values().stream().anyMatch(diff -> diff.hasChanges(withRecursion))
			|| listDiffs.values().stream().anyMatch(diff -> diff.hasChanges(withRecursion));
	}

	/** Like {@link #hasChanges(boolean)} for an attribute or element of another object. */
	boolean hasChangesAsPart(boolean withRecursion) {
		if (!withRecursion && oldValue instanceof Reference && newValue instanceof Reference) {
			String oldRef = ((Reference) oldValue).getRef();
			String newRef = ((Reference) newValue).getRef();
			boolean recursive = ((Reference) oldValue).getTarget() != null || ((Reference) newValue).getTarget() != null;
			if (recursive && oldRef != null && newRef != null) {
				return !oldRef.equals(newRef);
			}
		}
		return hasChanges(withRecursion);
	}

	private static void compareFields(Class<? extends Model> objType, Object oldObj, Object newObj, ObjectDiff objectDiff, ComparisonContext context) throws IllegalAccessException {
		for (Field field : objType.getDeclaredFields()) {
			if (Modifier.isTransient(field.getModifiers())) {
				continue;
			}
			field.setAccessible(true);
			Class<?> fieldType = field.getType();
			String fieldName = field.getName();
			boolean unrated = UNRATED.contains(fieldName);
			if (unrated) {
				context.enterUnrated();
			}
			if (String.class.isAssignableFrom(fieldType)) {
				compareString((Model) oldObj, (Model) newObj, objectDiff, field, fieldName);
			} else if (Model.class.isAssignableFrom(fieldType)) {
				compareModel(oldObj, newObj, objectDiff, field, fieldType, fieldName, context);
			} else if (Map.class.isAssignableFrom(fieldType)) {
				compareMaps(objType, oldObj, newObj, objectDiff, field, fieldName, context);
			} else if (List.class.isAssignableFrom(fieldType)) {
				compareLists(oldObj, newObj, objectDiff, field, fieldName, context);
			} else if (Integer.class.isAssignableFrom(fieldType)) {
				compareInteger((Model) oldObj, (Model) newObj, objectDiff, field, fieldName);
			} else if (fieldType == BigDecimal.class) {
				objectDiff.numberDiffs.put(fieldName, NumberDiff.compare((Model) oldObj, (Model) newObj, (BigDecimal) field.get(oldObj), (BigDecimal) field.get(newObj)));
			} else if (fieldType == boolean.class) {
				objectDiff.booleanDiffs.put(fieldName, BooleanDiff.compare(field.getBoolean(oldObj), field.getBoolean(newObj)));
			}
			if (unrated) {
				context.leaveUnrated();
			}
		}
	}

    private static void compareLists(Object oldObj, Object newObj, ObjectDiff objectDiff, Field field, String fieldName, ComparisonContext context) throws IllegalAccessException {
        ListDiff listDiff = ListDiff.compare((List) field.get(oldObj), (List) field.get(newObj), ALTERNATIVES.contains(fieldName), context);
        objectDiff.listDiffs.put(fieldName, listDiff);
    }

    private static void compareMaps(Class<? extends Model> objType, Object oldObj, Object newObj, ObjectDiff objectDiff, Field field, String fieldName, ComparisonContext context) throws IllegalAccessException {
        Map<String, Model> oldMap = (Map<String, Model>) field.get(oldObj);
        Map<String, Model> newMap = (Map<String, Model>) field.get(newObj);
        MapDiff mapDiff;
        if (objType == OpenApi.class && "paths".equals(fieldName)) {
            mapDiff = MapDiff.comparePaths(oldMap, newMap, context);
        } else if ("schemas".equals(fieldName)) {
            mapDiff = MapDiff.compareSchemaComponents(oldMap, newMap, context);
        } else {
            mapDiff = MapDiff.compare(oldMap, newMap, context);
        }
        objectDiff.mapDiffs.put(fieldName, mapDiff);
    }

    private static void compareModel(Object oldObj, Object newObj, ObjectDiff objectDiff, Field field, Class<?> fieldType, String fieldName, ComparisonContext context) throws IllegalAccessException {
        Object oldFieldObj = field.get(oldObj);
        Object newFieldObj = field.get(newObj);
        ObjectDiff objectDiffField = new ObjectDiff((Class<? extends Model>) fieldType);
        objectDiffField.setOldValue((Model) oldFieldObj);
        objectDiffField.setNewValue((Model) newFieldObj);
        if (oldFieldObj == null && newFieldObj == null) {
            objectDiffField.setChangeStatus(ChangeStatus.UNCHANGED);
            objectDiff.objectDiffs.put(fieldName, objectDiffField);
        } else if (oldFieldObj == null) {
            objectDiffField.setChangeStatus(ChangeStatus.ADDED);
            objectDiff.objectDiffs.put(fieldName, objectDiffField);
        } else if (newFieldObj == null) {
            objectDiffField.setChangeStatus(ChangeStatus.REMOVED);
            objectDiff.objectDiffs.put(fieldName, objectDiffField);
        } else {
            ObjectDiff fieldDiff = ObjectDiff.compare((Class<Model>) fieldType, oldFieldObj, newFieldObj, context);
            objectDiff.objectDiffs.put(fieldName, fieldDiff);
        }
    }

    private static void compareString(Model oldObj, Model newObj, ObjectDiff objectDiff, Field field, String fieldName) throws IllegalAccessException {
        String oldFieldValue = (String) field.get(oldObj);
        String newFieldValue = (String) field.get(newObj);
        StringDiff stringDiff = StringDiff.compare(oldObj, newObj, oldFieldValue, newFieldValue);
        objectDiff.stringDiffs.put(fieldName, stringDiff);
    }

	private static void compareInteger(Model oldObj, Model newObj, ObjectDiff objectDiff, Field field, String fieldName) throws IllegalAccessException {
		Integer oldFieldValue = (Integer) field.get(oldObj);
		Integer newFieldValue = (Integer) field.get(newObj);
		IntegerDiff integerDiff = IntegerDiff.compare(oldObj, newObj, oldFieldValue, newFieldValue);
		objectDiff.integerDiffs.put(fieldName, integerDiff);
	}

	public void addCompatibilityChange(ApiCompatibilityChange apiCompatibilityChange) {
		this.apiCompatibilityChanges.add(apiCompatibilityChange);
	}

    public boolean isNull() {
        return oldValue == null && newValue == null;
    }
}
