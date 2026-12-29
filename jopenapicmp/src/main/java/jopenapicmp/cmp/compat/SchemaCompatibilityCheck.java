package jopenapicmp.cmp.compat;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ApiCompatibilityCheck;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.diff.*;
import jopenapicmp.model.BooleanSchema;
import jopenapicmp.model.Model;
import jopenapicmp.model.Reference;
import jopenapicmp.model.openapi.Schema;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class SchemaCompatibilityCheck {
	private static final Map<String, String> WIDER_FORMATS = Map.of("int32", "int64", "float", "double");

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
		check(schemaDiff, usage, new Scope(schemaDiff, new HashSet<>()));
	}

	private static void check(ObjectDiff schemaDiff, Usage usage, Scope scope) {
		checkType(schemaDiff, usage);
		checkProperties(schemaDiff, usage, scope);
		checkRequired(schemaDiff, usage, scope);
		checkValues(schemaDiff, usage);
		checkPattern(schemaDiff, usage);
		checkFormat(schemaDiff, usage);
		checkLimit(schemaDiff, "minLength", true,
			select(usage, ApiCompatibilityChange.SCHEMA_MIN_LENGTH_INCREASED, ApiCompatibilityChange.RESPONSE_MIN_LENGTH_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MIN_LENGTH_DECREASED, ApiCompatibilityChange.RESPONSE_MIN_LENGTH_DECREASED));
		checkLimit(schemaDiff, "maxLength", false,
			select(usage, ApiCompatibilityChange.SCHEMA_MAX_LENGTH_INCREASED, ApiCompatibilityChange.RESPONSE_MAX_LENGTH_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MAX_LENGTH_DECREASED, ApiCompatibilityChange.RESPONSE_MAX_LENGTH_DECREASED));
		checkLimit(schemaDiff, "minItems", true,
			select(usage, ApiCompatibilityChange.SCHEMA_MIN_ITEMS_INCREASED, ApiCompatibilityChange.RESPONSE_MIN_ITEMS_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MIN_ITEMS_DECREASED, ApiCompatibilityChange.RESPONSE_MIN_ITEMS_DECREASED));
		checkLimit(schemaDiff, "maxItems", false,
			select(usage, ApiCompatibilityChange.SCHEMA_MAX_ITEMS_INCREASED, ApiCompatibilityChange.RESPONSE_MAX_ITEMS_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MAX_ITEMS_DECREASED, ApiCompatibilityChange.RESPONSE_MAX_ITEMS_DECREASED));
		checkRange(schemaDiff, "minimum", "exclusiveMinimum", true,
			select(usage, ApiCompatibilityChange.SCHEMA_MINIMUM_INCREASED, ApiCompatibilityChange.RESPONSE_MINIMUM_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MINIMUM_DECREASED, ApiCompatibilityChange.RESPONSE_MINIMUM_DECREASED));
		checkRange(schemaDiff, "maximum", "exclusiveMaximum", false,
			select(usage, ApiCompatibilityChange.SCHEMA_MAXIMUM_INCREASED, ApiCompatibilityChange.RESPONSE_MAXIMUM_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MAXIMUM_DECREASED, ApiCompatibilityChange.RESPONSE_MAXIMUM_DECREASED));
		checkLimit(schemaDiff, "minProperties", true,
			select(usage, ApiCompatibilityChange.SCHEMA_MIN_PROPERTIES_INCREASED, ApiCompatibilityChange.RESPONSE_MIN_PROPERTIES_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MIN_PROPERTIES_DECREASED, ApiCompatibilityChange.RESPONSE_MIN_PROPERTIES_DECREASED));
		checkLimit(schemaDiff, "maxProperties", false,
			select(usage, ApiCompatibilityChange.SCHEMA_MAX_PROPERTIES_INCREASED, ApiCompatibilityChange.RESPONSE_MAX_PROPERTIES_INCREASED),
			select(usage, ApiCompatibilityChange.SCHEMA_MAX_PROPERTIES_DECREASED, ApiCompatibilityChange.RESPONSE_MAX_PROPERTIES_DECREASED));
		checkUniqueItems(schemaDiff, usage);
		checkMultipleOf(schemaDiff, usage);
		checkAdditionalProperties(schemaDiff, usage, scope);
		checkDiscriminator(schemaDiff);
		checkAlternatives(schemaDiff, "oneOf", usage, scope);
		checkAlternatives(schemaDiff, "anyOf", usage, scope);
		checkItems(schemaDiff, usage, scope);
		checkAllOf(schemaDiff, usage, scope);
	}

	private static ApiCompatibilityChange select(Usage usage, ApiCompatibilityChange change, ApiCompatibilityChange responseChange) {
		return usage == Usage.RESPONSE ? responseChange : change;
	}

	private static void checkItems(ObjectDiff schemaDiff, Usage usage, Scope scope) {
		ObjectDiff itemsDiff = schemaDiff.getObjectDiffs().get("items");
		if (itemsDiff != null) {
			check(itemsDiff, usage, scope.of(itemsDiff));
		}
		ListDiff prefixItemsDiff = schemaDiff.getListDiffs().get("prefixItems");
		if (prefixItemsDiff != null) {
			for (ListDiff.ListDiffEntry<?> listDiffEntry : prefixItemsDiff.getListDiffsEntries()) {
				if (listDiffEntry.getObjectDiff() != null) {
					check(listDiffEntry.getObjectDiff(), usage, scope.of(listDiffEntry.getObjectDiff()));
				}
			}
		}
	}

	private static void checkAllOf(ObjectDiff schemaDiff, Usage usage, Scope scope) {
		ListDiff allOfDiff = schemaDiff.getListDiffs().get("allOf");
		if (allOfDiff == null) {
			return;
		}
		if (allOfDiff.isEmpty() && isAddedOrRemoved(allOfDiff)) {
			boolean added = allOfDiff.getChangeStatus() == ChangeStatus.ADDED;
			for (Object member : added ? allOfDiff.getNewValue() : allOfDiff.getOldValue()) {
				rateMember(member, added, usage, scope, allOfDiff);
			}
		}
		for (ListDiff.ListDiffEntry<?> listDiffEntry : allOfDiff.getListDiffsEntries()) {
			if (listDiffEntry.getChangeStatus() == ChangeStatus.ADDED) {
				rateMember(listDiffEntry.getNewValue(), true, usage, scope, listDiffEntry);
			} else if (listDiffEntry.getChangeStatus() == ChangeStatus.REMOVED) {
				rateMember(listDiffEntry.getOldValue(), false, usage, scope, listDiffEntry);
			} else if (listDiffEntry.getObjectDiff() != null) {
				// the elements describe the same object, hence properties can be moved between them
				check(listDiffEntry.getObjectDiff(), usage, scope);
			}
		}
	}

	/** Rates the properties of an element of allOf that exists in one version only. */
	private static void rateMember(Object member, boolean added, Usage usage, Scope scope, HasCompatibilityChanges diff) {
		ObjectProperties own = new ObjectProperties(member);
		for (String property : own.definitions.keySet()) {
			if (added) {
				rateAdded(property, scope, diff);
			} else {
				rateRemoved(property, usage, scope, diff);
			}
		}
		for (String property : own.required) {
			rateRequired(property, added, usage, scope, diff);
		}
	}

	/** A property that is defined at another place of the object in the old version is not new. */
	private static void rateAdded(String property, Scope scope, HasCompatibilityChanges diff) {
		if (!scope.oldProperties.contains(property)) {
			addOnce(diff, ApiCompatibilityChange.SCHEMA_PROPERTY_ADDED);
		}
	}

	/** A property that is defined at another place of the object in the new version is not removed, but it can differ. */
	private static void rateRemoved(String property, Usage usage, Scope scope, HasCompatibilityChanges diff) {
		if (scope.newProperties.contains(property)) {
			rateMoved(property, usage, scope, diff);
		} else if (scope.oldProperties.isExcluded(property, usage)) {
			// has not been part of the data before
			addOnce(diff, ApiCompatibilityChange.SCHEMA_PROPERTY_REMOVED);
		} else {
			addOnce(diff, select(usage, ApiCompatibilityChange.SCHEMA_PROPERTY_REMOVED, ApiCompatibilityChange.RESPONSE_PROPERTY_REMOVED));
		}
	}

	private static void rateMoved(String property, Usage usage, Scope scope, HasCompatibilityChanges diff) {
		List<Model> oldDefinitions = scope.oldProperties.definitions.get(property);
		List<Model> newDefinitions = scope.newProperties.definitions.get(property);
		if (oldDefinitions.size() != 1 || newDefinitions.size() != 1) {
			// it is unknown which of the definitions belong together
			return;
		}
		Model oldDefinition = oldDefinitions.get(0);
		Model newDefinition = newDefinitions.get(0);
		if (scope.moved.add(Arrays.asList(oldDefinition, newDefinition))) {
			ObjectDiff propertyDiff = ObjectDiff.compare(oldDefinition.getClass(), oldDefinition, newDefinition);
			check(propertyDiff, usage, scope.of(propertyDiff));
			checkAccess(property, propertyDiff, usage, scope);
			ApiCompatibilityCheck.findChanges(propertyDiff).forEach(change -> addOnce(diff, change));
		}
	}

	private static void rateRequired(String property, boolean added, Usage usage, Scope scope, HasCompatibilityChanges diff) {
		ObjectProperties own = added ? scope.newProperties : scope.oldProperties;
		ObjectProperties other = added ? scope.oldProperties : scope.newProperties;
		if (!own.required.contains(property) || other.required.contains(property) || own.isExcluded(property, usage)) {
			return;
		}
		addOnce(diff, added
			? select(usage, ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_ADDED, ApiCompatibilityChange.RESPONSE_PROPERTY_REQUIRED_ADDED)
			: select(usage, ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_REMOVED, ApiCompatibilityChange.RESPONSE_PROPERTY_REQUIRED_REMOVED));
	}

	private static void addOnce(HasCompatibilityChanges diff, ApiCompatibilityChange change) {
		if (!diff.getApiCompatibilityChanges().contains(change)) {
			diff.addCompatibilityChange(change);
		}
	}

	/** The object a schema belongs to: a schema and the elements of its allOf describe the same object. */
	private static class Scope {
		private final ObjectProperties oldProperties;
		private final ObjectProperties newProperties;
		/** the definitions of moved properties that have been compared, a recursive schema can contain itself */
		private final Set<List<Model>> moved;

		Scope(ObjectDiff schemaDiff, Set<List<Model>> moved) {
			this.oldProperties = new ObjectProperties(schemaDiff.getOldValue());
			this.newProperties = new ObjectProperties(schemaDiff.getNewValue());
			this.moved = moved;
		}

		/** Returns the scope of another object that is part of this one. */
		Scope of(ObjectDiff schemaDiff) {
			return new Scope(schemaDiff, moved);
		}
	}

	/** The properties of a schema including those of the elements of allOf. */
	private static class ObjectProperties {
		private final Map<String, List<Model>> definitions = new HashMap<>();
		private final Set<String> required = new HashSet<>();
		private final Set<Object> visited = Collections.newSetFromMap(new IdentityHashMap<>());

		ObjectProperties(Object schema) {
			add(schema);
		}

		boolean contains(String property) {
			return definitions.containsKey(property);
		}

		/** Properties that are only read are not part of requests, those that are only written are not part of responses. */
		boolean isExcluded(String property, Usage usage) {
			return definitions.getOrDefault(property, Collections.emptyList()).stream()
				.flatMap(definition -> Stream.of(definition, Reference.contentOf(definition)))
				.filter(Schema.class::isInstance)
				.map(Schema.class::cast)
				.anyMatch(schema -> usage == Usage.REQUEST && schema.isReadOnly() || usage == Usage.RESPONSE && schema.isWriteOnly());
		}

		private void add(Object element) {
			Object content = Reference.contentOf(element);
			if (content == null || !visited.add(content)) {
				return;
			}
			if (content instanceof Schema) {
				Schema schema = (Schema) content;
				add(schema.getProperties(), schema.getRequired(), schema.getAllOf());
			} else if (content instanceof jopenapicmp.model.asyncapi.Schema) {
				jopenapicmp.model.asyncapi.Schema schema = (jopenapicmp.model.asyncapi.Schema) content;
				add(schema.getProperties(), schema.getRequired(), schema.getAllOf());
			}
		}

		private void add(Map<String, ? extends Model> properties, List<String> requiredProperties, List<?> allOf) {
			if (properties != null) {
				properties.forEach((name, definition) -> {
					if (definition != null) {
						definitions.computeIfAbsent(name, k -> new ArrayList<>()).add(definition);
					}
				});
			}
			if (requiredProperties != null) {
				required.addAll(requiredProperties);
			}
			if (allOf != null) {
				allOf.forEach(this::add);
			}
		}
	}

	private static void checkRequired(ObjectDiff schemaDiff, Usage usage, Scope scope) {
		ListDiff requiredDiff = schemaDiff.getListDiffs().get("required");
		if (requiredDiff != null) {
			for (ListDiff.ListDiffEntry<?> listDiffEntry : requiredDiff.getListDiffsEntries()) {
				if (listDiffEntry.getChangeStatus() == ChangeStatus.ADDED) {
					rateRequired((String) listDiffEntry.getNewValue(), true, usage, scope, listDiffEntry);
				} else if (listDiffEntry.getChangeStatus() == ChangeStatus.REMOVED) {
					rateRequired((String) listDiffEntry.getOldValue(), false, usage, scope, listDiffEntry);
				}
			}
		}
	}

	private static void checkProperties(ObjectDiff schemaDiff, Usage usage, Scope scope) {
		MapDiff propertiesDiff = schemaDiff.getMapDiffs().get("properties");
		if (propertiesDiff != null) {
			for (Map.Entry<String, MapDiff.MapDiffEntry> mapEntry : propertiesDiff.getMapDiffEntries().entrySet()) {
				String property = mapEntry.getKey();
				MapDiff.MapDiffEntry mapDiffEntry = mapEntry.getValue();
				if (mapDiffEntry.getChangeStatus() == ChangeStatus.ADDED) {
					rateAdded(property, scope, mapDiffEntry);
					rateRequired(property, true, usage, scope, mapDiffEntry);
				} else if (mapDiffEntry.getChangeStatus() == ChangeStatus.REMOVED) {
					rateRemoved(property, usage, scope, mapDiffEntry);
				} else {
					check(mapDiffEntry.getObjectDiff(), usage, scope.of(mapDiffEntry.getObjectDiff()));
					checkAccess(property, mapDiffEntry.getObjectDiff(), usage, scope);
				}
			}
		}
	}

	/** Properties that are only read are not part of requests, those that are only written are not part of responses. */
	private static void checkAccess(String property, ObjectDiff propertyDiff, Usage usage, Scope scope) {
		if (usage == Usage.REQUEST) {
			checkFlag(propertyDiff, "readOnly", ApiCompatibilityChange.SCHEMA_PROPERTY_READ_ONLY_ADDED, ApiCompatibilityChange.SCHEMA_PROPERTY_READ_ONLY_REMOVED);
			BooleanDiff readOnlyDiff = propertyDiff.getBooleanDiffs().get("readOnly");
			boolean required = scope.newProperties.required.contains(property);
			if (required && readOnlyDiff != null && readOnlyDiff.isOldValue() && !readOnlyDiff.isNewValue()) {
				readOnlyDiff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_ADDED);
			}
		} else if (usage == Usage.RESPONSE) {
			checkFlag(propertyDiff, "writeOnly", ApiCompatibilityChange.RESPONSE_PROPERTY_WRITE_ONLY_ADDED, ApiCompatibilityChange.RESPONSE_PROPERTY_WRITE_ONLY_REMOVED);
		}
	}

	private static void checkType(ObjectDiff schemaDiff, Usage usage) {
		StringDiff typeDiff = schemaDiff.getStringDiffs().get("type");
		if (typeDiff == null) {
			return;
		}
		BooleanDiff nullableDiff = schemaDiff.getBooleanDiffs().get("nullable");
		Set<String> oldTypes = toTypes(typeDiff.getOldValue(), nullableDiff != null && nullableDiff.isOldValue());
		Set<String> newTypes = toTypes(typeDiff.getNewValue(), nullableDiff != null && nullableDiff.isNewValue());
		if (oldTypes.equals(newTypes)) {
			return;
		}
		HasCompatibilityChanges diff = typeDiff.getChangeStatus() == ChangeStatus.UNCHANGED ? nullableDiff : typeDiff;
		if (oldTypes.isEmpty() || newTypes.isEmpty()) {
			// a schema without a type allows all types, unless its type follows from other attributes
			if (!hasImplicitType(schemaDiff)) {
				diff.addCompatibilityChange(newTypes.isEmpty() ? extended(usage) : restricted(usage));
			}
		} else if (newTypes.containsAll(oldTypes)) {
			diff.addCompatibilityChange(extended(usage));
		} else if (oldTypes.containsAll(newTypes)) {
			diff.addCompatibilityChange(restricted(usage));
		} else {
			diff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_TYPE_CHANGED);
		}
	}

	private static ApiCompatibilityChange extended(Usage usage) {
		return select(usage, ApiCompatibilityChange.SCHEMA_TYPE_EXTENDED, ApiCompatibilityChange.RESPONSE_TYPE_EXTENDED);
	}

	private static ApiCompatibilityChange restricted(Usage usage) {
		return select(usage, ApiCompatibilityChange.SCHEMA_TYPE_RESTRICTED, ApiCompatibilityChange.RESPONSE_TYPE_RESTRICTED);
	}

	/** Specifications often omit the type of objects, arrays and composed schemas. */
	private static boolean hasImplicitType(ObjectDiff schemaDiff) {
		MapDiff propertiesDiff = schemaDiff.getMapDiffs().get("properties");
		ObjectDiff itemsDiff = schemaDiff.getObjectDiffs().get("items");
		return propertiesDiff != null && !propertiesDiff.isEmpty()
			|| itemsDiff != null && !itemsDiff.isNull()
			|| Stream.of("allOf", "anyOf", "oneOf").map(schemaDiff.getListDiffs()::get)
				.anyMatch(listDiff -> listDiff != null && (listDiff.getOldValue() != null || listDiff.getNewValue() != null));
	}

	/**
	 * A schema can have a list of types, e.g. <code>[null, string]</code>.
	 *
	 * @return empty if the type is not specified
	 */
	private static Set<String> toTypes(String type, boolean nullable) {
		if (type == null) {
			return Collections.emptySet();
		}
		Set<String> types = new HashSet<>(Arrays.asList(type.replaceAll("[\\[\\]]", "").split(", ")));
		if (nullable) {
			types.add("null");
		}
		return types;
	}

	/** A constant is the same as an enum with a single value. */
	private static void checkValues(ObjectDiff schemaDiff, Usage usage) {
		StringDiff constantDiff = schemaDiff.getStringDiffs().get("constant");
		if (constantDiff == null || constantDiff.getChangeStatus() == ChangeStatus.UNCHANGED) {
			checkEnum(schemaDiff, usage);
			return;
		}
		ListDiff enumDiff = schemaDiff.getListDiffs().get("enumeration");
		Set<String> oldValues = toValues(constantDiff.getOldValue(), enumDiff == null ? null : enumDiff.getOldValue());
		Set<String> newValues = toValues(constantDiff.getNewValue(), enumDiff == null ? null : enumDiff.getNewValue());
		if (oldValues.equals(newValues)) {
			return;
		}
		if (newValues.isEmpty() || !oldValues.isEmpty() && newValues.containsAll(oldValues)) {
			constantDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_CONST_REMOVED, ApiCompatibilityChange.RESPONSE_CONST_REMOVED));
		} else if (oldValues.isEmpty() || oldValues.containsAll(newValues)) {
			constantDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_CONST_ADDED, ApiCompatibilityChange.RESPONSE_CONST_ADDED));
		} else {
			constantDiff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_CONST_CHANGED);
		}
	}

	/** @return empty if all values are allowed */
	private static Set<String> toValues(String constant, List<?> enumeration) {
		if (constant != null) {
			return Collections.singleton(constant);
		}
		return enumeration == null ? Collections.emptySet() : enumeration.stream().map(String::valueOf).collect(Collectors.toSet());
	}

	private static void checkEnum(ObjectDiff schemaDiff, Usage usage) {
		ListDiff enumDiff = schemaDiff.getListDiffs().get("enumeration");
		if (enumDiff != null && isAddedOrRemoved(enumDiff)) {
			enumDiff.addCompatibilityChange(enumDiff.getChangeStatus() == ChangeStatus.ADDED
				? select(usage, ApiCompatibilityChange.SCHEMA_ENUM_ADDED, ApiCompatibilityChange.RESPONSE_ENUM_ADDED)
				: select(usage, ApiCompatibilityChange.SCHEMA_ENUM_REMOVED, ApiCompatibilityChange.RESPONSE_ENUM_REMOVED));
		} else if (enumDiff != null) {
			for (ListDiff.ListDiffEntry<?> listDiffEntry : enumDiff.getListDiffsEntries()) {
				if (listDiffEntry.getChangeStatus() == ChangeStatus.ADDED) {
					listDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_ENUM_VALUE_ADDED, ApiCompatibilityChange.RESPONSE_ENUM_VALUE_ADDED));
				} else if (listDiffEntry.getChangeStatus() == ChangeStatus.REMOVED) {
					listDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_ENUM_VALUE_REMOVED, ApiCompatibilityChange.RESPONSE_ENUM_VALUE_REMOVED));
				}
			}
		}
	}

	/**
	 * A limit that does not exist in one of the versions is treated like an infinite one.
	 *
	 * @param lowerLimit true for a minimum, false for a maximum
	 */
	private static void checkLimit(ObjectDiff schemaDiff, String name, boolean lowerLimit, ApiCompatibilityChange increased, ApiCompatibilityChange decreased) {
		IntegerDiff integerDiff = schemaDiff.getIntegerDiffs().get(name);
		if (integerDiff != null) {
			// lengths and numbers of elements are never negative
			Integer unlimited = lowerLimit ? 0 : null;
			Integer oldValue = integerDiff.getOldValue() == null ? unlimited : integerDiff.getOldValue();
			Integer newValue = integerDiff.getNewValue() == null ? unlimited : integerDiff.getNewValue();
			checkLimit(integerDiff, oldValue, newValue, lowerLimit, increased, decreased);
		}
	}

	/** Like {@link #checkLimit} for a limit that can be exclusive. */
	private static void checkRange(ObjectDiff schemaDiff, String name, String exclusiveName, boolean lowerLimit,
								   ApiCompatibilityChange increased, ApiCompatibilityChange decreased) {
		NumberDiff numberDiff = schemaDiff.getNumberDiffs().get(name);
		StringDiff exclusiveDiff = schemaDiff.getStringDiffs().get(exclusiveName);
		if (numberDiff == null || exclusiveDiff == null) {
			return;
		}
		Limit oldLimit = Limit.of(numberDiff.getOldValue(), exclusiveDiff.getOldValue(), lowerLimit);
		Limit newLimit = Limit.of(numberDiff.getNewValue(), exclusiveDiff.getNewValue(), lowerLimit);
		checkLimit(numberDiff.getChangeStatus() == ChangeStatus.UNCHANGED ? exclusiveDiff : numberDiff,
			oldLimit, newLimit, lowerLimit, increased, decreased);
	}

	/** An exclusive minimum is greater than the same inclusive one, an exclusive maximum is less. */
	private static class Limit implements Comparable<Limit> {
		private final BigDecimal value;
		private final int offset;

		private Limit(BigDecimal value, int offset) {
			this.value = value;
			this.offset = offset;
		}

		/**
		 * @param exclusive a number or, until OpenAPI 3.0, a boolean that refers to the inclusive limit
		 * @return the more restrictive limit or null if there is none
		 */
		static Limit of(BigDecimal inclusive, String exclusive, boolean lowerLimit) {
			int exclusiveOffset = lowerLimit ? 1 : -1;
			Limit limit = inclusive == null ? null : new Limit(inclusive, "true".equals(exclusive) ? exclusiveOffset : 0);
			if (exclusive == null || "true".equals(exclusive) || "false".equals(exclusive)) {
				return limit;
			}
			Limit exclusiveLimit = new Limit(new BigDecimal(exclusive), exclusiveOffset);
			return limit == null || exclusiveLimit.compareTo(limit) * exclusiveOffset > 0 ? exclusiveLimit : limit;
		}

		@Override
		public int compareTo(Limit other) {
			int result = value.compareTo(other.value);
			return result != 0 ? result : Integer.compare(offset, other.offset);
		}
	}

	private static void checkUniqueItems(ObjectDiff schemaDiff, Usage usage) {
		checkFlag(schemaDiff, "uniqueItems",
			select(usage, ApiCompatibilityChange.SCHEMA_UNIQUE_ITEMS_ADDED, ApiCompatibilityChange.RESPONSE_UNIQUE_ITEMS_ADDED),
			select(usage, ApiCompatibilityChange.SCHEMA_UNIQUE_ITEMS_REMOVED, ApiCompatibilityChange.RESPONSE_UNIQUE_ITEMS_REMOVED));
	}

	static void checkFlag(ObjectDiff diff, String name, ApiCompatibilityChange becameTrue, ApiCompatibilityChange becameFalse) {
		BooleanDiff booleanDiff = diff.getBooleanDiffs().get(name);
		if (booleanDiff != null && booleanDiff.getChangeStatus() == ChangeStatus.CHANGED) {
			booleanDiff.addCompatibilityChange(booleanDiff.isNewValue() ? becameTrue : becameFalse);
		}
	}

	private static void checkMultipleOf(ObjectDiff schemaDiff, Usage usage) {
		NumberDiff multipleOfDiff = schemaDiff.getNumberDiffs().get("multipleOf");
		if (multipleOfDiff == null || multipleOfDiff.getChangeStatus() == ChangeStatus.UNCHANGED) {
			return;
		}
		BigDecimal oldValue = multipleOfDiff.getOldValue();
		BigDecimal newValue = multipleOfDiff.getNewValue();
		if (newValue == null || oldValue != null && isMultiple(oldValue, newValue)) {
			multipleOfDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_MULTIPLE_OF_EXTENDED, ApiCompatibilityChange.RESPONSE_MULTIPLE_OF_EXTENDED));
		} else if (oldValue == null || isMultiple(newValue, oldValue)) {
			multipleOfDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_MULTIPLE_OF_RESTRICTED, ApiCompatibilityChange.RESPONSE_MULTIPLE_OF_RESTRICTED));
		} else {
			multipleOfDiff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_MULTIPLE_OF_CHANGED);
		}
	}

	private static boolean isMultiple(BigDecimal value, BigDecimal divisor) {
		return divisor.signum() != 0 && value.remainder(divisor).signum() == 0;
	}

	/** Additional properties of any type are allowed if the attribute is missing. */
	private static void checkAdditionalProperties(ObjectDiff schemaDiff, Usage usage, Scope scope) {
		ObjectDiff diff = schemaDiff.getObjectDiffs().get("additionalProperties");
		if (diff == null) {
			return;
		}
		boolean oldForbidden = "false".equals(BooleanSchema.of(diff.getOldValue()));
		boolean newForbidden = "false".equals(BooleanSchema.of(diff.getNewValue()));
		boolean oldUnrestricted = isUnrestricted(diff.getOldValue());
		boolean newUnrestricted = isUnrestricted(diff.getNewValue());
		if (oldForbidden && newForbidden || oldUnrestricted && newUnrestricted) {
			return;
		}
		if (oldForbidden) {
			diff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_ADDITIONAL_PROPERTIES_EXTENDED, ApiCompatibilityChange.RESPONSE_ADDITIONAL_PROPERTIES_ALLOWED));
		} else if (newUnrestricted) {
			diff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_ADDITIONAL_PROPERTIES_EXTENDED, ApiCompatibilityChange.RESPONSE_ADDITIONAL_PROPERTIES_EXTENDED));
		} else if (newForbidden || oldUnrestricted) {
			diff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_ADDITIONAL_PROPERTIES_RESTRICTED, ApiCompatibilityChange.RESPONSE_ADDITIONAL_PROPERTIES_RESTRICTED));
		} else {
			check(diff, usage, scope.of(diff));
		}
	}

	private static boolean isUnrestricted(Model schema) {
		return schema == null || "true".equals(BooleanSchema.of(schema))
			// the texts contain all attributes
			|| schema.toString().equals(new Schema().toString())
			|| schema.toString().equals(new jopenapicmp.model.asyncapi.Schema().toString());
	}

	private static void checkDiscriminator(ObjectDiff schemaDiff) {
		ObjectDiff discriminatorDiff = schemaDiff.getObjectDiffs().get("discriminator");
		if (discriminatorDiff == null) {
			return;
		}
		if (discriminatorDiff.getChangeStatus() != ChangeStatus.UNCHANGED) {
			discriminatorDiff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_DISCRIMINATOR_CHANGED);
			return;
		}
		StringDiff propertyDiff = discriminatorDiff.getStringDiffs().get("propertyName");
		if (propertyDiff != null && propertyDiff.getChangeStatus() != ChangeStatus.UNCHANGED) {
			propertyDiff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_DISCRIMINATOR_CHANGED);
		}
	}

	private static <T extends Comparable<T>> void checkLimit(HasCompatibilityChanges diff, T oldValue, T newValue, boolean lowerLimit,
															 ApiCompatibilityChange increased, ApiCompatibilityChange decreased) {
		if (oldValue == null && newValue == null) {
			return;
		}
		if (oldValue == null) {
			diff.addCompatibilityChange(lowerLimit ? increased : decreased);
		} else if (newValue == null) {
			diff.addCompatibilityChange(lowerLimit ? decreased : increased);
		} else if (newValue.compareTo(oldValue) != 0) {
			diff.addCompatibilityChange(newValue.compareTo(oldValue) > 0 ? increased : decreased);
		}
	}

	private static void checkPattern(ObjectDiff schemaDiff, Usage usage) {
		StringDiff patternDiff = schemaDiff.getStringDiffs().get("pattern");
		if (patternDiff == null) {
			return;
		}
		switch (patternDiff.getChangeStatus()) {
			case ADDED:
				patternDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_PATTERN_ADDED, ApiCompatibilityChange.RESPONSE_PATTERN_ADDED));
				break;
			case REMOVED:
				patternDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_PATTERN_REMOVED, ApiCompatibilityChange.RESPONSE_PATTERN_REMOVED));
				break;
			case CHANGED:
				patternDiff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_PATTERN_CHANGED);
				break;
			default:
				break;
		}
	}

	private static void checkFormat(ObjectDiff schemaDiff, Usage usage) {
		StringDiff formatDiff = schemaDiff.getStringDiffs().get("format");
		if (formatDiff == null || formatDiff.getChangeStatus() == ChangeStatus.UNCHANGED) {
			return;
		}
		String oldFormat = formatDiff.getOldValue();
		String newFormat = formatDiff.getNewValue();
		if (newFormat == null || oldFormat != null && newFormat.equals(WIDER_FORMATS.get(oldFormat))) {
			formatDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_FORMAT_EXTENDED, ApiCompatibilityChange.RESPONSE_FORMAT_EXTENDED));
		} else if (oldFormat == null || oldFormat.equals(WIDER_FORMATS.get(newFormat))) {
			formatDiff.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_FORMAT_RESTRICTED, ApiCompatibilityChange.RESPONSE_FORMAT_RESTRICTED));
		} else {
			formatDiff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_FORMAT_CHANGED);
		}
	}

	/** @param name oneOf or anyOf */
	private static void checkAlternatives(ObjectDiff schemaDiff, String name, Usage usage, Scope scope) {
		ListDiff listDiff = schemaDiff.getListDiffs().get(name);
		if (listDiff == null) {
			return;
		}
		if (isAddedOrRemoved(listDiff)) {
			listDiff.addCompatibilityChange(ApiCompatibilityChange.SCHEMA_ALTERNATIVES_CHANGED);
			return;
		}
		for (ListDiff.ListDiffEntry<?> listDiffEntry : listDiff.getListDiffsEntries()) {
			if (listDiffEntry.getChangeStatus() == ChangeStatus.ADDED) {
				listDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_ALTERNATIVE_ADDED, ApiCompatibilityChange.RESPONSE_ALTERNATIVE_ADDED));
			} else if (listDiffEntry.getChangeStatus() == ChangeStatus.REMOVED) {
				listDiffEntry.addCompatibilityChange(select(usage, ApiCompatibilityChange.SCHEMA_ALTERNATIVE_REMOVED, ApiCompatibilityChange.RESPONSE_ALTERNATIVE_REMOVED));
			} else if (listDiffEntry.getObjectDiff() != null) {
				check(listDiffEntry.getObjectDiff(), usage, scope.of(listDiffEntry.getObjectDiff()));
			}
		}
	}

	private static boolean isAddedOrRemoved(ListDiff listDiff) {
		return listDiff.getChangeStatus() == ChangeStatus.ADDED || listDiff.getChangeStatus() == ChangeStatus.REMOVED;
	}
}
