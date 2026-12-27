package jopenapicmp.cmp.compat;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.diff.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class SchemaCompatibilityCheck {

	/**
	 * Who reads the data described by the schema decides whether a change is backward or forward compatible.
	 */
	public enum Usage {
		/** payload of an AsyncAPI message */
		MESSAGE,
		/** written by the client of an OpenAPI operation */
		REQUEST,
		/** read by the client of an OpenAPI operation */
		RESPONSE
	}

	public static void check(ObjectDiff schemaDiff) {
		check(schemaDiff, Usage.MESSAGE);
	}

	public static void check(ObjectDiff schemaDiff, Usage usage) {
		checkType(schemaDiff, usage);
		checkProperties(schemaDiff, usage);
		checkRequired(schemaDiff, usage);
		checkEnum(schemaDiff, usage);
		checkLimit(schemaDiff, "minLength",
			select(usage, ApiCompatibilityChange.SCHEMA_MIN_LENGTH_INCREASED, ApiCompatibilityChange.RESPONSE_MIN_LENGTH_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MIN_LENGTH_DECREASED, ApiCompatibilityChange.RESPONSE_MIN_LENGTH_DECREASED));
		checkLimit(schemaDiff, "maxLength",
			select(usage, ApiCompatibilityChange.SCHEMA_MAX_LENGTH_INCREASED, ApiCompatibilityChange.RESPONSE_MAX_LENGTH_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MAX_LENGTH_DECREASED, ApiCompatibilityChange.RESPONSE_MAX_LENGTH_DECREASED));
		checkLimit(schemaDiff, "minimum",
			select(usage, ApiCompatibilityChange.SCHEMA_MINIMUM_INCREASED, ApiCompatibilityChange.RESPONSE_MINIMUM_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MINIMUM_DECREASED, ApiCompatibilityChange.RESPONSE_MINIMUM_DECREASED));
		checkLimit(schemaDiff, "maximum",
			select(usage, ApiCompatibilityChange.SCHEMA_MAXIMUM_INCREASED, ApiCompatibilityChange.RESPONSE_MAXIMUM_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MAXIMUM_DECREASED, ApiCompatibilityChange.RESPONSE_MAXIMUM_DECREASED));
		if (usage != Usage.MESSAGE) {
			checkItems(schemaDiff, usage);
			checkAllOf(schemaDiff, usage);
		}
	}

	private static ApiCompatibilityChange select(Usage usage, ApiCompatibilityChange change, ApiCompatibilityChange responseChange) {
		return usage == Usage.RESPONSE ? responseChange : change;
	}

	private static void checkItems(ObjectDiff schemaDiff, Usage usage) {
		ObjectDiff itemsDiff = schemaDiff.getObjectDiffs().get("items");
		if (itemsDiff != null) {
			check(itemsDiff, usage);
		}
	}

	private static void checkAllOf(ObjectDiff schemaDiff, Usage usage) {
		ListDiff allOfDiff = schemaDiff.getListDiffs().get("allOf");
		if (allOfDiff != null) {
			for (ListDiff.ListDiffEntry<?> listDiffEntry : allOfDiff.getListDiffsEntries()) {
				if (listDiffEntry.getObjectDiff() != null) {
					check(listDiffEntry.getObjectDiff(), usage);
				}
			}
		}
	}

	private static void checkRequired(ObjectDiff schemaDiff, Usage usage) {
		ListDiff requiredDiff = schemaDiff.getListDiffs().get("required");
		if (requiredDiff != null) {
			for (ListDiff.ListDiffEntry<?> listDiffEntry : requiredDiff.getListDiffsEntries()) {
				ChangeStatus changeStatus = listDiffEntry.getChangeStatus();
				switch (changeStatus) {
					case ADDED:
						listDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_ADDED, ApiCompatibilityChange.RESPONSE_PROPERTY_REQUIRED_ADDED));
						break;
					case REMOVED:
						listDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_REMOVED, ApiCompatibilityChange.RESPONSE_PROPERTY_REQUIRED_REMOVED));
						break;
				}
			}
		}
	}

	private static void checkProperties(ObjectDiff schemaDiff, Usage usage) {
		MapDiff propertiesDiff = schemaDiff.getMapDiffs().get("properties");
		if (propertiesDiff != null) {
			for (Map.Entry<String, MapDiff.MapDiffEntry> mapEntry : propertiesDiff.getMapDiffEntries().entrySet()) {
				MapDiff.MapDiffEntry mapDiffEntry = mapEntry.getValue();
				if (mapDiffEntry.getChangeStatus() == ChangeStatus.ADDED) {
					mapDiffEntry.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_PROPERTY_ADDED);
					if (isRequiredAdded(schemaDiff, mapEntry.getKey())) {
						mapDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_ADDED, ApiCompatibilityChange.RESPONSE_PROPERTY_REQUIRED_ADDED));
					}
				} else if (mapDiffEntry.getChangeStatus() == ChangeStatus.REMOVED) {
					mapDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_PROPERTY_REMOVED, ApiCompatibilityChange.RESPONSE_PROPERTY_REMOVED));
				} else {
					check(mapDiffEntry.getObjectDiff(), usage);
				}
			}
		}
	}

	private static boolean isRequiredAdded(ObjectDiff schemaDiff, String property) {
		ListDiff requiredDiff = schemaDiff.getListDiffs().get("required");
		ListDiff.ListDiffEntry<String> requiredEntry = requiredDiff == null ? null : requiredDiff.getListDiffEntryByName(property);
		return requiredEntry != null && requiredEntry.getChangeStatus() == ChangeStatus.ADDED;
	}

	private static void checkType(ObjectDiff schemaDiff, Usage usage) {
		StringDiff typeDiff = schemaDiff.getStringDiffs().get("type");
		if (typeDiff != null) {
			if (typeDiff.getChangeStatus() == ChangeStatus.CHANGED) {
				Set<String> oldTypes = toTypes(typeDiff.getOldValue());
				Set<String> newTypes = toTypes(typeDiff.getNewValue());
				if (newTypes.containsAll(oldTypes)) {
					typeDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_TYPE_EXTENDED, ApiCompatibilityChange.RESPONSE_TYPE_EXTENDED));
				} else if (oldTypes.containsAll(newTypes)) {
					typeDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_TYPE_RESTRICTED, ApiCompatibilityChange.RESPONSE_TYPE_RESTRICTED));
				} else {
					typeDiff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_TYPE_CHANGED);
				}
			}
		}
	}

	/** A schema can have a list of types, e.g. <code>[null, string]</code>. */
	private static Set<String> toTypes(String type) {
		return new HashSet<>(Arrays.asList(type.replaceAll("[\\[\\]]", "").split(", ")));
	}

	private static void checkEnum(ObjectDiff schemaDiff, Usage usage) {
		ListDiff enumDiff = schemaDiff.getListDiffs().get("enumeration");
		if (enumDiff != null) {
			for (ListDiff.ListDiffEntry<?> listDiffEntry : enumDiff.getListDiffsEntries()) {
				if (listDiffEntry.getChangeStatus() == ChangeStatus.ADDED) {
					listDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_ENUM_VALUE_ADDED, ApiCompatibilityChange.RESPONSE_ENUM_VALUE_ADDED));
				} else if (listDiffEntry.getChangeStatus() == ChangeStatus.REMOVED) {
					listDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_ENUM_VALUE_REMOVED, ApiCompatibilityChange.RESPONSE_ENUM_VALUE_REMOVED));
				}
			}
		}
	}

	private static void checkLimit(ObjectDiff schemaDiff, String name, ApiCompatibilityChange increased, ApiCompatibilityChange decreased) {
		IntegerDiff integerDiff = schemaDiff.getIntegerDiffs().get(name);
		if (integerDiff != null && integerDiff.getChangeStatus() == ChangeStatus.CHANGED) {
			integerDiff.addCompatibilityChange(integerDiff.getNewValue().compareTo(integerDiff.getOldValue()) > 0 ? increased : decreased);
		}
		NumberDiff numberDiff = schemaDiff.getNumberDiffs().get(name);
		if (numberDiff != null && numberDiff.getChangeStatus() == ChangeStatus.CHANGED) {
			numberDiff.addCompatibilityChange(numberDiff.getNewValue().compareTo(numberDiff.getOldValue()) > 0 ? increased : decreased);
		}
	}
}
