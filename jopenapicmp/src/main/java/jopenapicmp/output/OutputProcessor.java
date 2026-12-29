package jopenapicmp.output;

import jopenapicmp.JAsyncApiCmpTechnicalException;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.diff.*;
import jopenapicmp.model.BooleanSchema;
import jopenapicmp.model.Model;
import jopenapicmp.model.openapi.Callback;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class OutputProcessor {

    private final OutputSink ot;

    public OutputProcessor(OutputSink outputSink) {
        this.ot = outputSink;
    }

    public void process(ObjectDiff objectDiff) {
        printTopLevel(ot, objectDiff, new Indent(0, false));
    }

    private void printTopLevel(OutputSink ot, ObjectDiff objectDiff, Indent indent) {
        Field[] declaredFields = objectDiff.getType().getDeclaredFields();
        for (Field field : declaredFields) {
            Class<?> type = field.getType();
            String name = field.getName();
            if (type == String.class) {
				StringDiff stringDiff = objectDiff.getStringDiffs().get(name);
				if (stringDiff != null) {
					printStringDiff(ot, indent, name, stringDiff);
				}
			} else if (type == int.class) {
				IntegerDiff integerDiff = objectDiff.getIntegerDiffs().get(name);
				if (integerDiff != null) {
					printIntegerDiff(ot, indent, name, integerDiff);
				}
			} else if (type == Map.class) {
                MapDiff mapDiff = objectDiff.getMapDiffs().get(name);
                if (mapDiff != null) {
                    printMapDiff(ot, indent, name, mapDiff);
                }
            } else if (type == List.class) {
                ListDiff listDiff = objectDiff.getListDiffs().get(name);
                if (listDiff != null) {
                    printListDiff(ot, indent, name, listDiff);
                }
            } else {
                ObjectDiff objectDiff1 = objectDiff.getObjectDiffs().get(name);
                if (objectDiff1 != null) {
                    printObjectDiff(ot, indent, name, objectDiff1);
                }
            }
        }
    }

	private void process(OutputSink ot, ObjectDiff objectDiff, Indent indent) {
		boolean printRef = printRefField(ot, indent, objectDiff);
		if (!printRef) {
			for (Map.Entry<String, StringDiff> stringDiff : objectDiff.getStringDiffs().entrySet()) {
				String key = stringDiff.getKey();
				StringDiff value = stringDiff.getValue();
				printStringDiff(ot, indent, key, value);
			}
			for (Map.Entry<String, ObjectDiff> objectDiffEntry : objectDiff.getObjectDiffs().entrySet()) {
				printObjectDiff(ot, indent, objectDiffEntry.getKey(), objectDiffEntry.getValue());
			}
			for (Map.Entry<String, MapDiff> mapDiffEntry : objectDiff.getMapDiffs().entrySet()) {
				if (objectDiff.getType() == Callback.class) {
					// the entries are the attributes of the callback
					mapDiffEntry.getValue().getMapDiffEntries().forEach((key, value) -> printMapDiffEntries(ot, indent, key, value));
					continue;
				}
				printMapDiff(ot, indent, mapDiffEntry.getKey(), mapDiffEntry.getValue());
			}
			for (Map.Entry<String, ListDiff> listDiffEntry : objectDiff.getListDiffs().entrySet()) {
				printListDiff(ot, indent, listDiffEntry.getKey(), listDiffEntry.getValue());
			}
			for (Map.Entry<String, IntegerDiff> integerDiffEntry : objectDiff.getIntegerDiffs().entrySet()) {
				printIntegerDiff(ot, indent, integerDiffEntry.getKey(), integerDiffEntry.getValue());
			}
			for (Map.Entry<String, NumberDiff> numberDiffEntry : objectDiff.getNumberDiffs().entrySet()) {
				printNumberDiff(ot, indent, numberDiffEntry.getKey(), numberDiffEntry.getValue());
			}
			for (Map.Entry<String, BooleanDiff> booleanDiffEntry : objectDiff.getBooleanDiffs().entrySet()) {
				printBooleanDiff(ot, indent, booleanDiffEntry.getKey(), booleanDiffEntry.getValue());
			}
			if (objectDiff.getChangeStatus() == ChangeStatus.ADDED) {
				printModel(ot, indent, objectDiff.getNewValue(), objectDiff.getChangeStatus());
			} else if (objectDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				printModel(ot, indent, objectDiff.getOldValue(), objectDiff.getChangeStatus());
			}
		}
    }

	private boolean printRefField(OutputSink ot, Indent indent, ObjectDiff objectDiff) {
		StringDiff stringDiff = objectDiff.getStringDiffs().get("ref");
		if (stringDiff != null && !stringDiff.isNull() && isPrintedElsewhere(stringDiff.getOldValue()) && isPrintedElsewhere(stringDiff.getNewValue())) {
			ot.stringDiff(indent, "ref", stringDiff.getOldValue(), stringDiff.getNewValue(), stringDiff.getChangeStatus(), null);
			return true;
		}
		return false;
	}

	/** The content of other files is not part of the output, hence it has to be printed at the place of the reference. */
	private static boolean isPrintedElsewhere(String reference) {
		return reference == null || reference.startsWith("#");
	}

	private void printListDiff(OutputSink ot, Indent indent, String key, ListDiff listDiff) {
        List<?> wholeList = null;
        if (listDiff.isEmpty()) {
            // the comparison does not create entries if the attribute is missing in one of the versions
            if (listDiff.getChangeStatus() == ChangeStatus.ADDED) {
                wholeList = listDiff.getNewValue();
            } else if (listDiff.getChangeStatus() == ChangeStatus.REMOVED) {
                wholeList = listDiff.getOldValue();
            }
        }
        boolean hasElements = !listDiff.isEmpty() || wholeList != null && !wholeList.isEmpty();
        if (hasElements || !listDiff.getApiCompatibilityChanges().isEmpty()) {
            ot.listDiffStart(indent, key, listDiff.getChangeStatus(), listDiff);
            for (ListDiff.ListDiffEntry<?> listDiffEntry : listDiff.getListDiffsEntries()) {
                printListDiffEntries(ot, indent.incDefault(), listDiffEntry);
            }
            if (wholeList != null) {
                printList(ot, indent.incDefault(), wholeList, listDiff.getChangeStatus());
            }
        }
    }

    private void printList(OutputSink ot, Indent indent, List<?> list, ChangeStatus changeStatus) {
        for (Object element : list) {
            if (element instanceof Model) {
                ot.listDiffModelStart(indent);
                printModel(ot, indent.incListIndent().nextTimeNoIndent(), (Model) element, changeStatus);
            } else {
                ot.listDiffEntryString(indent, element, changeStatus, null);
            }
        }
    }

    private void printListDiffEntries(OutputSink ot, Indent indent, ListDiff.ListDiffEntry<?> listDiffEntry) {
        if (listDiffEntry.getType() == ListDiff.ListDiffEntryType.STRING) {
            switch (listDiffEntry.getChangeStatus()) {
				case UNCHANGED:
				case ADDED:
                        ot.listDiffEntryString(indent, listDiffEntry.getNewValue(), listDiffEntry.getChangeStatus(), listDiffEntry);
						break;
				case REMOVED:
                        ot.listDiffEntryString(indent, listDiffEntry.getOldValue(), listDiffEntry.getChangeStatus(), listDiffEntry);
						break;
            }
        } else if (listDiffEntry.getType() == ListDiff.ListDiffEntryType.MODEL) {
            boolean sameLine = ot.listDiffModelStart(indent, listDiffEntry.getChangeStatus(), listDiffEntry);
            ObjectDiff objectDiff = listDiffEntry.getObjectDiff();
            if (!objectDiff.isNull()) {
                Indent elementIndent = indent.incListIndent();
                printObjectDiff(ot, sameLine ? elementIndent.nextTimeNoIndent() : elementIndent, objectDiff);
            }
        }
    }

    private void printMapDiff(OutputSink ot, Indent indent, String key, MapDiff mapDiff) {
        if (!mapDiff.isEmpty()) {
            ot.mapDiffStart(indent, key, mapDiff.getChangeStatus());
            for (Map.Entry<String, MapDiff.MapDiffEntry> mapDiffEntry : mapDiff.getMapDiffEntries().entrySet()) {
                printMapDiffEntries(ot, indent.incDefault(), mapDiffEntry.getKey(), mapDiffEntry.getValue());
            }
        }
    }

    private void printMapDiffEntries(OutputSink ot, Indent indent, String key, MapDiff.MapDiffEntry mapDiffEntry) {
        if (mapDiffEntry.getStringDiff() != null) {
            printStringDiff(ot, indent, key, mapDiffEntry.getStringDiff());
            return;
        }
        ot.mapDiffEntry(indent, key, mapDiffEntry.getChangeStatus(), mapDiffEntry);
        ObjectDiff objectDiff = mapDiffEntry.getObjectDiff();
        if (!objectDiff.isNull()) {
            process(ot, objectDiff, indent.incDefault());
        }
    }

    private void printObjectDiff(OutputSink ot, Indent indent, String key, ObjectDiff objectDiff) {
        String oldBoolean = BooleanSchema.of(objectDiff.getOldValue());
        String newBoolean = BooleanSchema.of(objectDiff.getNewValue());
        boolean onlyBooleans = (oldBoolean != null || objectDiff.getOldValue() == null) && (newBoolean != null || objectDiff.getNewValue() == null);
        if (!objectDiff.isNull() && onlyBooleans) {
            ChangeStatus status = StringDiff.compare(null, null, oldBoolean, newBoolean).getChangeStatus();
            ot.stringDiff(indent, key, oldBoolean, newBoolean, status, objectDiff);
        } else if (!objectDiff.isNull()) {
            ot.objectDiffStart(indent, key, objectDiff.getChangeStatus(), objectDiff);
            printObjectDiff(ot, indent.incDefault(), objectDiff);
        }
    }

    private void printObjectDiff(OutputSink ot, Indent indent, ObjectDiff objectDiff) {
        if (objectDiff.getChangeStatus() == ChangeStatus.ADDED) {
            printModel(ot, indent, objectDiff.getNewValue(), objectDiff.getChangeStatus());
        } else if (objectDiff.getChangeStatus() == ChangeStatus.REMOVED) {
            printModel(ot, indent, objectDiff.getOldValue(), objectDiff.getChangeStatus());
        } else {
            process(ot, objectDiff, indent);
        }
    }

    private void printModel(OutputSink os, Indent indent, Model model, ChangeStatus changeStatus) {
        try {
            Class<? extends Model> aClass = model.getClass();
            Field[] declaredFields = aClass.getDeclaredFields();
			boolean refField = printRefField(os, indent, model, changeStatus, declaredFields);
			if (!refField) {
				for (Field field : declaredFields) {
					field.setAccessible(true);
					Class<?> type = field.getType();
					Object value = field.get(model);
					if (value != null) {
						if (String.class.isAssignableFrom(type)) {
							os.stringDiff(indent, field.getName(), (String) value, changeStatus, null);
						} else if (Number.class.isAssignableFrom(type)) {
							os.stringDiff(indent, field.getName(), value.toString(), changeStatus, null);
						} else if (Map.class.isAssignableFrom(type)) {
							Map<String, Object> map = (Map<String, Object>) value;
							for (Map.Entry<String, Object> entry : map.entrySet()) {
								Object entryValue = entry.getValue();
								if (entryValue instanceof String) {
									os.stringDiff(indent, entry.getKey(), (String) entryValue, changeStatus, null);
								} else if (entryValue instanceof Model) {
									os.stringDiff(indent, entry.getKey(), "", changeStatus, null);
									printModel(os, indent.incDefault(), (Model) entryValue, changeStatus);
								}
							}
						} else if (List.class.isAssignableFrom(type)) {
							List list = (List) value;
							if (!list.isEmpty()) {
								Object o = list.get(0);
								if (o instanceof String) {
									os.listDiffStart(indent, field.getName(), changeStatus);
									for (Object s : list) {
										os.listDiffEntryString(indent, s, changeStatus, null);
									}
								} else if (o instanceof Model) {
									os.listDiffStart(indent, field.getName(), changeStatus);
									for (Object m : list) {
										os.listDiffEntryMap(indent.incDefault());
										printModel(os, indent.incDefault().incListIndent().nextTimeNoIndent(), (Model) m, changeStatus);
									}
								}
							}
						} else if (Model.class.isAssignableFrom(type)) {
							Model m = (Model) value;
							if (BooleanSchema.of(m) != null) {
								os.stringDiff(indent, field.getName(), BooleanSchema.of(m), changeStatus, null);
								continue;
							}
							os.objectDiffStart(indent, field.getName(), changeStatus);
							printModel(os, indent.incDefault(), m, changeStatus);
						}
					}
				}
			}
        } catch (SecurityException | IllegalAccessException e) {
            throw new JAsyncApiCmpTechnicalException("Failed to access field: " + e.getMessage(), e);
        }
    }

	private static boolean printRefField(OutputSink ot, Indent indent, Model model, ChangeStatus changeStatus, Field[] declaredFields) throws IllegalAccessException {
		boolean refField = false;
		for (Field field : declaredFields) {
			if ("ref".equals(field.getName())) {
				field.setAccessible(true);
				Object value = field.get(model);
				refField = value instanceof String && !((String) value).isEmpty();
				if (refField) {
					ot.stringDiff(indent, field.getName(), (String) value, changeStatus, null);
					break;
				}
			}
		}
		return refField;
	}

	private void printStringDiff(OutputSink ot, Indent indent, String key, StringDiff value) {
        if (!value.isNull()) {
            ot.stringDiff(indent, key, value.getOldValue(), value.getNewValue(), value.getChangeStatus(), value);
        }
    }

	/* the model does not know whether an unchanged value was present in the specification, hence only changes are printed */
	private void printBooleanDiff(OutputSink ot, Indent indent, String name, BooleanDiff booleanDiff) {
		if (booleanDiff.getChangeStatus() == ChangeStatus.CHANGED) {
			ot.stringDiff(indent, name, String.valueOf(booleanDiff.isOldValue()), String.valueOf(booleanDiff.isNewValue()), booleanDiff.getChangeStatus(), booleanDiff);
		}
	}

	private void printNumberDiff(OutputSink ot, Indent indent, String name, NumberDiff numberDiff) {
		if (!numberDiff.isNull()) {
			ot.stringDiff(indent, name, Objects.toString(numberDiff.getOldValue(), null), Objects.toString(numberDiff.getNewValue(), null), numberDiff.getChangeStatus(), numberDiff);
		}
	}

	private void printIntegerDiff(OutputSink ot, Indent indent, String name, IntegerDiff integerDiff) {
		if (!integerDiff.isNull()) {
			ot.integerDiff(indent, name, integerDiff.getOldValue(), integerDiff.getNewValue(), integerDiff.getChangeStatus(), integerDiff);
		}
	}
}
