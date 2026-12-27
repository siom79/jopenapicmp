package jopenapicmp.cmp.diff;

import jopenapicmp.JAsyncApiCmpUserException;
import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.HasCompatibilityChanges;
import jopenapicmp.model.Model;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@ToString
public class ObjectDiff implements DiffModel, HasCompatibilityChanges {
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
                Field[] declaredFields = objType.getDeclaredFields();
                for (Field field : declaredFields) {
                    field.setAccessible(true);
                    Class<?> fieldType = field.getType();
                    String fieldName = field.getName();
                    if (String.class.isAssignableFrom(fieldType)) {
                        compareString((Model) oldObj, (Model) newObj, objectDiff, field, fieldName);
                    } else if (Model.class.isAssignableFrom(fieldType)) {
                        compareModel(oldObj, newObj, objectDiff, field, fieldType, fieldName);
                    } else if (Map.class.isAssignableFrom(fieldType)) {
                        compareMaps(oldObj, newObj, objectDiff, field, fieldName);
                    } else if (List.class.isAssignableFrom(fieldType)) {
                        compareLists(oldObj, newObj, objectDiff, field, fieldName);
                    } else if (Integer.class.isAssignableFrom(fieldType)) {
						compareInteger((Model) oldObj, (Model) newObj, objectDiff, field, fieldName);
					} else if (fieldType == BigDecimal.class) {
						objectDiff.numberDiffs.put(fieldName, NumberDiff.compare((Model) oldObj, (Model) newObj, (BigDecimal) field.get(oldObj), (BigDecimal) field.get(newObj)));
					} else if (fieldType == boolean.class) {
						objectDiff.booleanDiffs.put(fieldName, BooleanDiff.compare(field.getBoolean(oldObj), field.getBoolean(newObj)));
					}
                }
            }
            return objectDiff;
        } catch (IllegalAccessException e) {
            throw new JAsyncApiCmpUserException("Failed to access field: " + e.getMessage(), e);
        }
    }

    private static void compareLists(Object oldObj, Object newObj, ObjectDiff objectDiff, Field field, String fieldName) throws IllegalAccessException {
        ListDiff listDiff = ListDiff.compare((List) field.get(oldObj), (List) field.get(newObj));
        objectDiff.listDiffs.put(fieldName, listDiff);
    }

    private static void compareMaps(Object oldObj, Object newObj, ObjectDiff objectDiff, Field field, String fieldName) throws IllegalAccessException {
        MapDiff mapDiff = MapDiff.compare((Map<String, Model>) field.get(oldObj), (Map<String, Model>) field.get(newObj));
        objectDiff.mapDiffs.put(fieldName, mapDiff);
    }

    private static void compareModel(Object oldObj, Object newObj, ObjectDiff objectDiff, Field field, Class<?> fieldType, String fieldName) throws IllegalAccessException {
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
            ObjectDiff fieldDiff = ObjectDiff.compare((Class<Model>) fieldType, oldFieldObj, newFieldObj);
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
