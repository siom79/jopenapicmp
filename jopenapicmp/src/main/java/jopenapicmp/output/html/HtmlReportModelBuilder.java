package jopenapicmp.output.html;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.PathCompatibilityCheck;
import jopenapicmp.cmp.diff.BooleanDiff;
import jopenapicmp.cmp.diff.IntegerDiff;
import jopenapicmp.cmp.diff.ListDiff;
import jopenapicmp.cmp.diff.MapDiff;
import jopenapicmp.cmp.diff.NumberDiff;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.cmp.diff.StringDiff;
import jopenapicmp.model.BooleanSchema;
import jopenapicmp.model.Model;
import jopenapicmp.model.openapi.Parameter;
import jopenapicmp.output.html.HtmlReport.Card;
import jopenapicmp.output.html.HtmlReport.Row;
import jopenapicmp.output.html.HtmlReport.Status;
import jopenapicmp.output.html.HtmlReport.Usage;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Creates the content of the HTML report from the result of the comparison. The status of maps and lists is not
 * evaluated, as it does not reflect changes of their elements.
 */
public class HtmlReportModelBuilder {
	/** Maps whose keys identify the element without naming the map. */
	private static final Set<String> TRANSPARENT_MAPS = new HashSet<>(Arrays.asList("content", "responses", "properties", "pathItems"));
	private static final Map<String, String> NOUNS = new HashMap<>();
	private static final Map<String, String> OPERATION_GROUPS = new LinkedHashMap<>();
	private static final Map<String, String> CHANNEL_GROUPS = new LinkedHashMap<>();

	static {
		NOUNS.put("properties", "property");
		NOUNS.put("patternProperties", "pattern property");
		NOUNS.put("content", "media type");
		NOUNS.put("requestBody", "request body");
		NOUNS.put("requestBodies", "request body");
		NOUNS.put("required", "required property");
		NOUNS.put("enumeration", "enum value");
		NOUNS.put("enumProperty", "enum value");
		NOUNS.put("securitySchemes", "security scheme");
		NOUNS.put("serverVariables", "server variable");
		NOUNS.put("correlationIds", "correlation ID");
		NOUNS.put("pathItems", "path item");
		NOUNS.put("externalDocs", "external docs");
		NOUNS.put("replies", "reply");
		NOUNS.put("replyAddresses", "reply address");
		NOUNS.put("items", "items");
		NOUNS.put("headers", "header");
		NOUNS.put("bindings", "bindings");
		NOUNS.put("security", "security requirement");

		OPERATION_GROUPS.put("parameters", "Parameters");
		OPERATION_GROUPS.put("requestBody", "Request body");
		OPERATION_GROUPS.put("responses", "Responses");
		OPERATION_GROUPS.put("callbacks", "Callbacks");

		CHANNEL_GROUPS.put("parameters", "Parameters");
		CHANNEL_GROUPS.put("subscribe", "Subscribe");
		CHANNEL_GROUPS.put("publish", "Publish");
		CHANNEL_GROUPS.put("messages", "Messages");
	}

	private final HtmlReport report = new HtmlReport();
	private ComponentUsages usages;

	public static HtmlReport build(ObjectDiff objectDiff) {
		HtmlReportModelBuilder builder = new HtmlReportModelBuilder();
		builder.addApi(objectDiff);
		return builder.report;
	}

	private void addApi(ObjectDiff api) {
		usages = new ComponentUsages(api.getOldValue(), api.getNewValue());
		StringDiff openApiVersion = api.getStringDiffs().get("openapi");
		StringDiff asyncApiVersion = api.getStringDiffs().get("asyncapi");
		StringDiff version = openApiVersion != null ? openApiVersion : asyncApiVersion;
		if (version != null) {
			report.setSpecification(openApiVersion != null ? "OpenAPI" : "AsyncAPI", version.getOldValue(), version.getNewValue());
		}
		ObjectDiff info = api.getObjectDiffs().get("info");
		if (info != null && info.getStringDiffs().get("version") != null) {
			StringDiff apiVersion = info.getStringDiffs().get("version");
			report.setApiVersions(apiVersion.getOldValue(), apiVersion.getNewValue());
		}

		Card document = new Card("document", "", "Document", Status.MODIFIED, true);
		for (Field field : ModelLines.fieldsOf(api.getType())) {
			switch (field.getName()) {
				case "info":
				case "servers":
				case "tags":
				case "security":
					String title = capitalize(field.getName());
					Card card = new Card("section", "", title, Status.MODIFIED, true);
					new Walker(card, usages, title).field(api, field, new Location("", ""));
					addCard(card);
					break;
				case "paths":
					addPaths(api.getMapDiffs().get("paths"), "path", true);
					break;
				case "webhooks":
					addPaths(api.getMapDiffs().get("webhooks"), "webhook", false);
					break;
				case "channels":
				case "operations":
					addElements(api.getMapDiffs().get(field.getName()), nounOf(field.getName()), "", true);
					break;
				case "components":
					addComponents(api.getObjectDiffs().get("components"));
					break;
				default:
					new Walker(document, usages, "Document").field(api, field, new Location("", ""));
			}
		}
		if (document.rows().findAny().isPresent()) {
			report.getCards().add(0, document);
		}
	}

	private void addCard(Card card) {
		if (card.rows().findAny().isPresent()) {
			report.getCards().add(card);
		}
	}

	private void addPaths(MapDiff paths, String noun, boolean rated) {
		if (paths == null) {
			return;
		}
		for (Map.Entry<String, MapDiff.MapDiffEntry> entry : new TreeMap<>(paths.getMapDiffEntries()).entrySet()) {
			MapDiff.MapDiffEntry path = entry.getValue();
			if (path.getChangeStatus() == ChangeStatus.ADDED || path.getChangeStatus() == ChangeStatus.REMOVED) {
				addWholePath(noun, entry.getKey(), path, rated);
			} else {
				addPathItem(noun, entry.getKey(), path.getObjectDiff(), rated);
			}
		}
	}

	/** Adds a card for each operation of a new or removed path. */
	private void addWholePath(String noun, String name, MapDiff.MapDiffEntry path, boolean rated) {
		boolean added = path.getChangeStatus() == ChangeStatus.ADDED;
		Model pathItem = added ? path.getNewValue() : path.getOldValue();
		boolean hasOperation = false;
		for (Field field : ModelLines.fieldsOf(pathItem.getClass())) {
			if (PathCompatibilityCheck.METHODS.contains(field.getName())) {
				Object operation = ModelLines.valueOf(field, pathItem);
				if (operation != null) {
					hasOperation = true;
					addWholeCard("operation", methodPrefix(field.getName()), name, field.getName(), operation, added, path.getApiCompatibilityChanges(), rated);
				}
			}
		}
		if (!hasOperation) {
			addWholeCard(noun, "", name, name, pathItem, added, path.getApiCompatibilityChanges(), rated);
		}
	}

	private void addPathItem(String noun, String name, ObjectDiff pathItem, boolean rated) {
		Card pathCard = new Card(noun, "", name, Status.MODIFIED, rated);
		Walker walker = new Walker(pathCard, usages, capitalize(noun));
		for (Field field : ModelLines.fieldsOf(pathItem.getType())) {
			if (!PathCompatibilityCheck.METHODS.contains(field.getName())) {
				if ("parameters".equals(field.getName())) {
					new Walker(pathCard, usages, "Parameters").field(pathItem, field, new Location("", ""));
				} else {
					walker.field(pathItem, field, new Location("", ""));
				}
			}
		}
		addCard(pathCard);
		for (String method : PathCompatibilityCheck.METHODS) {
			ObjectDiff operation = pathItem.getObjectDiffs().get(method);
			if (operation != null && !operation.isNull()) {
				addElement("operation", methodPrefix(method), name, method, operation, operation.getChangeStatus(),
					operation.getApiCompatibilityChanges(), OPERATION_GROUPS, rated);
			}
		}
	}

	private void addComponents(ObjectDiff components) {
		if (components == null || components.isNull()) {
			return;
		}
		if (components.getChangeStatus() == ChangeStatus.ADDED || components.getChangeStatus() == ChangeStatus.REMOVED) {
			boolean added = components.getChangeStatus() == ChangeStatus.ADDED;
			addWholeCard("section", "", "Components", "components", added ? components.getNewValue() : components.getOldValue(), added,
				Collections.emptyList(), false);
			return;
		}
		for (Field field : ModelLines.fieldsOf(components.getType())) {
			int first = report.getCards().size();
			MapDiff section = components.getMapDiffs().get(field.getName());
			// security schemes are used by their name instead of a reference, hence they are rated themselves
			boolean securitySchemes = "securitySchemes".equals(field.getName());
			addElements(section, nounOf(field.getName()), "components › " + field.getName() + " › ", securitySchemes);
			if (securitySchemes) {
				continue;
			}
			for (Card card : report.getCards().subList(first, report.getCards().size())) {
				boolean referable = isReferable(section.getMapDiffEntries().get(card.getName()).getObjectDiff());
				String reference = ComponentUsages.referenceTo(field.getName(), card.getName());
				card.getGroups().forEach(group -> group.getRows().replaceAll(row -> usages.rate(reference, row, referable)));
			}
		}
	}

	/** Not all models know whether they have been a reference. If the component is a reference itself, its usages have the target. */
	private static boolean isReferable(ObjectDiff component) {
		boolean hasRef = ModelLines.fieldsOf(component.getType()).stream().anyMatch(field -> "ref".equals(field.getName()));
		StringDiff ref = component.getStringDiffs().get("ref");
		return hasRef && (ref == null || ref.isNull());
	}

	private void addElements(MapDiff mapDiff, String noun, String prefix, boolean rated) {
		if (mapDiff == null) {
			return;
		}
		Map<String, String> groups = Collections.emptyMap();
		if ("channel".equals(noun)) {
			groups = CHANNEL_GROUPS;
		}
		for (Map.Entry<String, MapDiff.MapDiffEntry> entry : new TreeMap<>(mapDiff.getMapDiffEntries()).entrySet()) {
			MapDiff.MapDiffEntry element = entry.getValue();
			addElement(noun, prefix, entry.getKey(), entry.getKey(), element.getObjectDiff(), element.getChangeStatus(),
				element.getApiCompatibilityChanges(), groups, rated);
		}
	}

	private void addElement(String noun, String prefix, String name, String key, ObjectDiff diff, ChangeStatus status,
							List<ApiCompatibilityChange> changes, Map<String, String> groups, boolean rated) {
		if (status == ChangeStatus.ADDED || status == ChangeStatus.REMOVED) {
			boolean added = status == ChangeStatus.ADDED;
			addWholeCard(noun, prefix, name, key, added ? diff.getNewValue() : diff.getOldValue(), added, changes, rated);
			return;
		}
		Card card = new Card(noun, prefix, name, Status.MODIFIED, rated);
		Location root = new Location("", "");
		Walker walker = new Walker(card, usages, capitalize(noun));
		for (Field field : ModelLines.fieldsOf(diff.getType())) {
			if (!groups.containsKey(field.getName())) {
				walker.field(diff, field, root);
			}
		}
		groups.forEach((fieldName, group) -> {
			for (Field field : ModelLines.fieldsOf(diff.getType())) {
				if (field.getName().equals(fieldName)) {
					new Walker(card, usages, group).field(diff, field, root);
				}
			}
		});
		addCard(card);
	}

	private void addWholeCard(String noun, String prefix, String name, String key, Object model, boolean added,
							  List<ApiCompatibilityChange> changes, boolean rated) {
		Card card = new Card(noun, prefix, name, added ? Status.NEW : Status.REMOVED, rated);
		card.group(capitalize(noun)).getRows().add(wholeRow(noun, prefix + name, key, model, added, changes, true, rated));
		report.getCards().add(card);
	}

	private static Row wholeRow(String noun, String member, String key, Object value, boolean added,
								List<ApiCompatibilityChange> changes, boolean element, boolean rated) {
		List<String> lines = ModelLines.of(key, value);
		List<String> none = Collections.emptyList();
		return new Row(noun, member, added ? Status.NEW : Status.REMOVED, rated, changes, element, added ? none : lines, added ? lines : none);
	}

	private static String methodPrefix(String method) {
		return method.toUpperCase(Locale.ROOT) + " ";
	}

	private static String nounOf(String fieldName) {
		String noun = NOUNS.get(fieldName);
		if (noun != null) {
			return noun;
		}
		return fieldName.endsWith("s") ? fieldName.substring(0, fieldName.length() - 1) : fieldName;
	}

	private static String capitalize(String s) {
		return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
	}

	/** Position within a card. Within a schema the names are separated by dots. */
	private static class Location {
		private final String path;
		private final String separator;
		/** the components this position is part of */
		private final List<ComponentLocation> components;

		Location(String path, String separator) {
			this(path, separator, Collections.emptyList());
		}

		private Location(String path, String separator, List<ComponentLocation> components) {
			this.path = path;
			this.separator = separator;
			this.components = components;
		}

		private Location move(UnaryOperator<Location> step) {
			Location moved = step.apply(this);
			return new Location(moved.path, moved.separator, components.stream()
				.map(c -> new ComponentLocation(c.reference, c.usedAt, step.apply(c.location))).collect(Collectors.toList()));
		}

		Location down(String name) {
			return move(l -> new Location(l.path + l.separator + name, " › "));
		}

		Location property(String name) {
			return move(l -> new Location(l.path + l.separator + name, "."));
		}

		Location items() {
			return move(l -> new Location(l.path + "[]", "."));
		}

		Location component(String reference) {
			List<ComponentLocation> extended = new ArrayList<>(components);
			extended.add(new ComponentLocation(reference, path, new Location("", "")));
			return new Location(path, separator, extended);
		}

		boolean isRoot() {
			return path.isEmpty();
		}
	}

	/** Position relative to the definition of a component. */
	private static class ComponentLocation {
		private final String reference;
		private final String usedAt;
		private final Location location;

		ComponentLocation(String reference, String usedAt, Location location) {
			this.reference = reference;
			this.usedAt = usedAt;
			this.location = location;
		}
	}

	/** Collects the changes of a part of the specification as rows of a group. */
	private static class Walker {
		private final Card card;
		private final ComponentUsages usages;
		private final String group;

		Walker(Card card, ComponentUsages usages, String group) {
			this.card = card;
			this.usages = usages;
			this.group = group;
		}

		/**
		 * @param location the position of the changed element or attribute
		 */
		private void add(Location location, Row row) {
			card.group(group).getRows().add(row);
			if (card.isRated()) {
				for (ComponentLocation component : location.components) {
					String place = component.usedAt.isEmpty() ? group : group + " › " + component.usedAt;
					usages.add(component.reference, component.location.path, new Usage(card.getTitle(), place, row));
				}
			}
		}

		private void object(ObjectDiff diff, Location parent) {
			String reference = ComponentUsages.sameReference(diff.getStringDiffs().get("ref"));
			Location location = reference == null ? parent : parent.component(reference);
			for (Field field : ModelLines.fieldsOf(diff.getType())) {
				field(diff, field, location);
			}
		}

		void field(ObjectDiff diff, Field field, Location location) {
			String fieldName = field.getName();
			String name = ModelLines.nameOf(field);
			StringDiff stringDiff = diff.getStringDiffs().get(fieldName);
			if (stringDiff != null) {
				value(name, location, stringDiff.getOldValue(), stringDiff.getNewValue(), stringDiff.getChangeStatus(), stringDiff.getApiCompatibilityChanges());
			}
			IntegerDiff integerDiff = diff.getIntegerDiffs().get(fieldName);
			if (integerDiff != null) {
				value(name, location, integerDiff.getOldValue(), integerDiff.getNewValue(), integerDiff.getChangeStatus(), integerDiff.getApiCompatibilityChanges());
			}
			NumberDiff numberDiff = diff.getNumberDiffs().get(fieldName);
			if (numberDiff != null) {
				value(name, location, numberDiff.getOldValue(), numberDiff.getNewValue(), numberDiff.getChangeStatus(), numberDiff.getApiCompatibilityChanges());
			}
			BooleanDiff booleanDiff = diff.getBooleanDiffs().get(fieldName);
			if (booleanDiff != null) {
				value(name, location, booleanDiff.isOldValue(), booleanDiff.isNewValue(), booleanDiff.getChangeStatus(), booleanDiff.getApiCompatibilityChanges());
			}
			ObjectDiff objectDiff = diff.getObjectDiffs().get(fieldName);
			if (objectDiff != null && !objectDiff.isNull()) {
				child(fieldName, name, objectDiff, location);
			}
			MapDiff mapDiff = diff.getMapDiffs().get(fieldName);
			if (mapDiff != null) {
				map(fieldName, mapDiff, location);
			}
			ListDiff listDiff = diff.getListDiffs().get(fieldName);
			if (listDiff != null) {
				list(fieldName, name, listDiff, location);
			}
		}

		private void value(String name, Location location, Object oldValue, Object newValue, ChangeStatus status, List<ApiCompatibilityChange> changes) {
			if (status != ChangeStatus.UNCHANGED) {
				Location changed = location.down(name);
				add(changed, new Row(name, changed.path, toStatus(status), card.isRated(), changes, false,
					linesOf(name, oldValue), linesOf(name, newValue)));
			}
		}

		private static List<String> linesOf(String name, Object value) {
			return value == null ? Collections.emptyList() : ModelLines.of(name, value);
		}

		private void child(String fieldName, String name, ObjectDiff diff, Location location) {
			if (diff.getChangeStatus() == ChangeStatus.ADDED || diff.getChangeStatus() == ChangeStatus.REMOVED) {
				boolean added = diff.getChangeStatus() == ChangeStatus.ADDED;
				Location changed = location.down(name);
				add(changed, wholeRow(nounOf(fieldName), changed.path, name, added ? diff.getNewValue() : diff.getOldValue(), added,
					diff.getApiCompatibilityChanges(), true, card.isRated()));
				return;
			}
			if (BooleanSchema.of(diff.getOldValue()) != null || BooleanSchema.of(diff.getNewValue()) != null) {
				String oldBoolean = BooleanSchema.of(diff.getOldValue());
				if (oldBoolean == null || !oldBoolean.equals(BooleanSchema.of(diff.getNewValue()))) {
					value(name, location, diff.getOldValue(), diff.getNewValue(), ChangeStatus.CHANGED, diff.getApiCompatibilityChanges());
				}
				return;
			}
			Location childLocation;
			if ("items".equals(fieldName)) {
				childLocation = location.items();
			} else if ("schema".equals(fieldName) || location.isRoot() && isNamedByGroup(fieldName)) {
				childLocation = location;
			} else {
				childLocation = location.down(name);
			}
			object(diff, childLocation);
		}

		private boolean isNamedByGroup(String fieldName) {
			return group.equalsIgnoreCase(nounOf(fieldName));
		}

		private void map(String fieldName, MapDiff mapDiff, Location location) {
			for (Map.Entry<String, MapDiff.MapDiffEntry> entry : new TreeMap<>(mapDiff.getMapDiffEntries()).entrySet()) {
				MapDiff.MapDiffEntry element = entry.getValue();
				boolean namedByContext = TRANSPARENT_MAPS.contains(fieldName) || location.isRoot() && group.equalsIgnoreCase(fieldName);
				String name = namedByContext ? entry.getKey() : nounOf(fieldName) + " " + entry.getKey();
				StringDiff stringDiff = element.getStringDiff();
				if (stringDiff != null) {
					if (stringDiff.getChangeStatus() != ChangeStatus.UNCHANGED) {
						Location changed = location.down(name);
						add(changed, new Row(nounOf(fieldName), changed.path, toStatus(stringDiff.getChangeStatus()), card.isRated(),
							stringDiff.getApiCompatibilityChanges(), false, linesOf(entry.getKey(), stringDiff.getOldValue()), linesOf(entry.getKey(), stringDiff.getNewValue())));
					}
					continue;
				}
				Location elementLocation = "properties".equals(fieldName) ? location.property(name) : location.down(name);
				element(fieldName, entry.getKey(), elementLocation, element.getObjectDiff(), element.getChangeStatus(), element.getApiCompatibilityChanges());
			}
		}

		private void list(String fieldName, String name, ListDiff listDiff, Location location) {
			if (!listDiff.getApiCompatibilityChanges().isEmpty()) {
				// the rating concerns the whole list
				Location changed = location.down(name);
				add(changed, new Row(name, changed.path, toStatus(listDiff.getChangeStatus()), card.isRated(), listDiff.getApiCompatibilityChanges(),
					false, linesOf(name, listDiff.getOldValue()), linesOf(name, listDiff.getNewValue())));
				return;
			}
			if (listDiff.isEmpty() && (listDiff.getChangeStatus() == ChangeStatus.ADDED || listDiff.getChangeStatus() == ChangeStatus.REMOVED)) {
				// the comparison does not create entries if the attribute is missing in one of the versions
				boolean added = listDiff.getChangeStatus() == ChangeStatus.ADDED;
				List<?> list = added ? listDiff.getNewValue() : listDiff.getOldValue();
				if (!list.isEmpty()) {
					Location changed = location.down(name);
					add(changed, wholeRow(name, changed.path, name, list, added, Collections.emptyList(), false, card.isRated()));
				}
				return;
			}
			int index = 0;
			for (ListDiff.ListDiffEntry<?> entry : listDiff.getListDiffsEntries()) {
				index++;
				ChangeStatus status = entry.getChangeStatus();
				if (entry.getType() == ListDiff.ListDiffEntryType.MODEL) {
					Object model = entry.getNewValue() != null ? entry.getNewValue() : entry.getOldValue();
					String id = idOf(model, index);
					boolean namedByContext = location.isRoot() && group.equalsIgnoreCase(fieldName);
					Location elementLocation = location.down(namedByContext ? id : nounOf(fieldName) + " " + id);
					element(fieldName, nounOf(fieldName), elementLocation, entry.getObjectDiff(), status, entry.getApiCompatibilityChanges());
				} else if (status == ChangeStatus.ADDED || status == ChangeStatus.REMOVED) {
					boolean added = status == ChangeStatus.ADDED;
					Object value = added ? entry.getNewValue() : entry.getOldValue();
					Location changed = location.down(name).down(String.valueOf(value));
					add(changed, wholeRow(nounOf(fieldName), changed.path, name, Collections.singletonList(value), added,
						entry.getApiCompatibilityChanges(), false, card.isRated()));
				}
			}
		}

		private void element(String fieldName, String key, Location location, ObjectDiff diff, ChangeStatus status, List<ApiCompatibilityChange> changes) {
			if (status == ChangeStatus.ADDED || status == ChangeStatus.REMOVED) {
				boolean added = status == ChangeStatus.ADDED;
				add(location, wholeRow(nounOf(fieldName), location.path, key, added ? diff.getNewValue() : diff.getOldValue(), added, changes, true, card.isRated()));
			} else {
				object(diff, location);
			}
		}

		private static String idOf(Object model, int index) {
			for (String candidate : Arrays.asList("name", "messageId", "title", "url", "ref")) {
				for (Field field : ModelLines.fieldsOf(model.getClass())) {
					if (field.getName().equals(candidate) && ModelLines.valueOf(field, model) != null) {
						String id = String.valueOf(ModelLines.valueOf(field, model));
						boolean hasIn = model instanceof Parameter && ((Parameter) model).getIn() != null;
						return hasIn ? id + " (" + ((Parameter) model).getIn() + ")" : id;
					}
				}
			}
			return "#" + index;
		}

		private static Status toStatus(ChangeStatus status) {
			switch (status) {
				case ADDED:
					return Status.NEW;
				case REMOVED:
					return Status.REMOVED;
				default:
					return Status.MODIFIED;
			}
		}
	}
}
