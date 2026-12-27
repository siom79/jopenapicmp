package jopenapicmp.cmp.diff;

import jopenapicmp.JAsyncApiCmpTechnicalException;
import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.HasCompatibilityChanges;
import jopenapicmp.model.Model;
import jopenapicmp.model.asyncapi.ListId;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Getter
@Setter
@ToString
public class ListDiff implements DiffModel {
    private List oldValue;
    private List newValue;
    private ChangeStatus changeStatus = ChangeStatus.UNCHANGED;
    private List<ListDiffEntry<?>> listDiffsEntries = new ArrayList<>();

    public enum ListDiffEntryType {
        STRING,
        MODEL
    }

    @Getter
    @Setter
    @ToString
    public static class ListDiffEntry<T> implements DiffModel, HasCompatibilityChanges {
        ListDiffEntryType type;
        private T oldValue;
        private T newValue;
        private ChangeStatus changeStatus = ChangeStatus.UNCHANGED;
        private ObjectDiff objectDiff;
		private List<ApiCompatibilityChange> apiCompatibilityChanges = new ArrayList<>();

		public void addCompatibilityChange(ApiCompatibilityChange apiCompatibilityChange) {
			this.apiCompatibilityChanges.add(apiCompatibilityChange);
		}
    }


    public static ListDiff compare(List oldValue, List newValue) {
        ListDiff listDiff = new ListDiff();
        listDiff.setOldValue(oldValue);
        listDiff.setNewValue(newValue);
        if (oldValue == null && newValue == null) {
            listDiff.setChangeStatus(ChangeStatus.UNCHANGED);
        } else if (oldValue == null) {
            listDiff.setChangeStatus(ChangeStatus.ADDED);
        } else if (newValue == null) {
            listDiff.setChangeStatus(ChangeStatus.REMOVED);
        } else {
            if (oldValue.isEmpty() && newValue.isEmpty()) {
                listDiff.setChangeStatus(ChangeStatus.UNCHANGED);
            } else if (oldValue.isEmpty()) {
                compareListOneEmpty(newValue, ChangeStatus.ADDED, listDiff);
                listDiff.setChangeStatus(ChangeStatus.ADDED);
            } else if (newValue.isEmpty()) {
                compareListOneEmpty(oldValue, ChangeStatus.REMOVED, listDiff);
                listDiff.setChangeStatus(ChangeStatus.REMOVED);
            } else {
                compareLists(oldValue, newValue, listDiff);
                listDiff.setChangeStatus(ChangeStatus.UNCHANGED);
            }
        }
        return listDiff;
    }

    private static void compareLists(List oldList, List newList, ListDiff listDiff) {
        Object v = oldList.get(0);
        if (v instanceof String) {
            compareListsString(oldList, newList, listDiff);
        } else if (v instanceof Model) {
            compareListsModel(oldList, newList, listDiff);
        }
    }

    /**
     * Elements are matched by their id (see {@link ListId}), name or title. Elements without such a value
     * are matched in the order of their appearance.
     */
    private static void compareListsModel(List oldList, List newList, ListDiff listDiff) {
        Field idField = getIdField(oldList.get(0).getClass(), oldList, newList);
        List<Object> unmatchedNew = new ArrayList<>(newList);
        for (Object o : oldList) {
            Object id = getId(idField, o);
            Object foundInNew = null;
            for (Object n : unmatchedNew) {
                if (Objects.equals(id, getId(idField, n))) {
                    foundInNew = n;
                    break;
                }
            }
            ListDiffEntry<Model> listDiffEntry = new ListDiffEntry<>();
            listDiffEntry.setType(ListDiffEntryType.MODEL);
            listDiffEntry.setOldValue((Model) o);
            listDiffEntry.setNewValue((Model) foundInNew);
            listDiffEntry.setObjectDiff(ObjectDiff.compare((Class<? extends Model>) o.getClass(), o, foundInNew));
            if (foundInNew != null) {
                removeSame(unmatchedNew, foundInNew);
            } else {
                listDiffEntry.setChangeStatus(ChangeStatus.REMOVED);
            }
            listDiff.listDiffsEntries.add(listDiffEntry);
        }
        for (Object n : unmatchedNew) {
            ListDiffEntry<Model> listDiffEntry = new ListDiffEntry<>();
            listDiffEntry.setType(ListDiffEntryType.MODEL);
            listDiffEntry.setNewValue((Model) n);
            listDiffEntry.setObjectDiff(ObjectDiff.compare((Class<? extends Model>) n.getClass(), null, n));
            listDiffEntry.setChangeStatus(ChangeStatus.ADDED);
            listDiff.listDiffsEntries.add(listDiffEntry);
        }
    }

    private static void removeSame(List<Object> list, Object element) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == element) {
                list.remove(i);
                return;
            }
        }
    }

    private static Object getId(Field idField, Object o) {
        try {
            return idField == null ? null : idField.get(o);
        } catch (IllegalAccessException e) {
            throw new JAsyncApiCmpTechnicalException("Unable to access field: " + e.getMessage(), e);
        }
    }

    private static Field getIdField(Class<?> aClass, List oldList, List newList) {
        Field[] declaredFields = aClass.getDeclaredFields();
		Field idField = null;
		Field nameField = null;
		Field titleField = null;
        for (Field field : declaredFields) {
            ListId annotation = field.getAnnotation(ListId.class);
            if (annotation != null) {
				idField = field;
                field.setAccessible(true);
            }
			if ("name".equals(field.getName())) {
				field.setAccessible(true);
				nameField = field;
			}
			if ("title".equals(field.getName())) {
				field.setAccessible(true);
				titleField = field;
			}
        }
		if (idField != null && hasFieldValue(idField, newList)) {
			return idField;
		}
		if (nameField != null && hasFieldValue(nameField, newList)) {
			return nameField;
		}
		return titleField;
	}

	private static boolean hasFieldValue(Field field, List list) {
		return list.stream().anyMatch(o -> {
			try {
				return field.get(o) != null;
			} catch (IllegalAccessException e) {
				return false;
			}
		});
	}

    private static void compareListsString(List oldList, List newList, ListDiff listDiff) {
        List<String> processedNew = new ArrayList<>();
        for (Object o : oldList) {
            boolean foundInNew = false;
            for (Object n : newList) {
                if (n.equals(o)) {
                    foundInNew = true;
                    break;
                }
            }
            ListDiffEntry<String> listDiffEntry = new ListDiffEntry<>();
            listDiffEntry.setType(ListDiffEntryType.STRING);
            listDiffEntry.setOldValue((String) o);
            if (foundInNew) {
                listDiffEntry.setNewValue((String) o);
                listDiffEntry.setChangeStatus(ChangeStatus.UNCHANGED);
                processedNew.add((String) o);
            } else {
                listDiffEntry.setChangeStatus(ChangeStatus.REMOVED);
            }
            listDiff.listDiffsEntries.add(listDiffEntry);
        }
        for (Object n : newList) {
            if (processedNew.contains(n)) {
                continue;
            }
            ListDiffEntry<String> listDiffEntry = new ListDiffEntry<>();
            listDiffEntry.setType(ListDiffEntryType.STRING);
            listDiffEntry.setNewValue((String) n);
            listDiffEntry.setChangeStatus(ChangeStatus.ADDED);
            listDiff.listDiffsEntries.add(listDiffEntry);
        }
    }

    private static void compareListOneEmpty(List list, ChangeStatus changeStatus, ListDiff listDiff) {
        Object v = list.get(0);
        if (v instanceof String) {
            for (Object o : list) {
                ListDiffEntry<String> listDiffEntry = new ListDiffEntry<>();
                listDiffEntry.setType(ListDiffEntryType.STRING);
                if (changeStatus == ChangeStatus.ADDED) {
                    listDiffEntry.setNewValue((String) o);
                } else if (changeStatus == ChangeStatus.REMOVED) {
                    listDiffEntry.setOldValue((String) o);
                }
                listDiffEntry.setChangeStatus(changeStatus);
                listDiff.listDiffsEntries.add(listDiffEntry);
            }
        } else if (v instanceof Model) {
            for (Object o : list) {
                ListDiffEntry<Model> listDiffEntry = new ListDiffEntry<>();
                listDiffEntry.setType(ListDiffEntryType.MODEL);
                if (changeStatus == ChangeStatus.ADDED) {
                    listDiffEntry.setNewValue((Model) o);
                    listDiffEntry.setObjectDiff(ObjectDiff.compare((Class<? extends Model>) o.getClass(), null, o));
                } else if (changeStatus == ChangeStatus.REMOVED) {
                    listDiffEntry.setOldValue((Model) o);
                    listDiffEntry.setObjectDiff(ObjectDiff.compare((Class<? extends Model>) o.getClass(), o, null));
                }
                listDiffEntry.setChangeStatus(changeStatus);
                listDiff.listDiffsEntries.add(listDiffEntry);
            }
        }
    }

    public boolean isEmpty() {
        return this.listDiffsEntries.isEmpty();
    }

	public ListDiffEntry<String> getListDiffEntryByName(String name) {
		for (ListDiffEntry<?> listDiffEntry : this.listDiffsEntries) {
			if (listDiffEntry.getType() == ListDiffEntryType.STRING) {
				ListDiffEntry<String> listDiffEntryStr = (ListDiffEntry<String>) listDiffEntry;
				if (name.equals(listDiffEntryStr.newValue) || name.equals(listDiffEntryStr.oldValue)) {
					return listDiffEntryStr;
				}
			}
		}
		return null;
	}
}
