package jopenapicmp.output.html;

import jopenapicmp.cmp.ApiCompatibilityChange;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Content of the HTML report: one card per operation, channel, component, etc. that has changed.
 */
@Getter
public class HtmlReport {

	/** Compatibility of a change, ordered from harmless to severe. */
	public enum Severity {
		/** the component is not used by the rest of the specification */
		NOT_USED,
		/** no compatibility rule exists for this change or for this part of the specification */
		NOT_RATED,
		COMPATIBLE,
		FORWARD_INCOMPATIBLE,
		BACKWARD_INCOMPATIBLE
	}

	public enum Status {
		NEW, REMOVED, MODIFIED
	}

	public enum SemverLevel {
		NONE, PATCH, MINOR, MAJOR
	}

	private final List<Card> cards = new ArrayList<>();
	private String specification = "";
	private String oldSpecificationVersion;
	private String newSpecificationVersion;
	private String oldApiVersion;
	private String newApiVersion;

	void setSpecification(String name, String oldVersion, String newVersion) {
		this.specification = name;
		this.oldSpecificationVersion = oldVersion;
		this.newSpecificationVersion = newVersion;
	}

	void setApiVersions(String oldVersion, String newVersion) {
		this.oldApiVersion = oldVersion;
		this.newApiVersion = newVersion;
	}

	public Stream<Row> rows() {
		return cards.stream().flatMap(Card::rows);
	}

	/** Changes of components are not counted, as they are counted where the component is used. */
	public long count(Severity severity) {
		return rows().filter(r -> !r.isComponent() && r.getSeverity() == severity).count();
	}

	public SemverLevel getSemverLevel() {
		if (count(Severity.BACKWARD_INCOMPATIBLE) > 0) {
			return SemverLevel.MAJOR;
		}
		boolean hasNewElement = cards.stream().filter(Card::isRated).flatMap(Card::rows).anyMatch(r -> r.isElement() && r.getStatus() == Status.NEW);
		if (count(Severity.FORWARD_INCOMPATIBLE) > 0 || hasNewElement) {
			return SemverLevel.MINOR;
		}
		return rows().findAny().isPresent() ? SemverLevel.PATCH : SemverLevel.NONE;
	}

	@Getter
	public static class Card {
		/** e.g. operation, channel, schema */
		private final String kind;
		/** muted part of the title, e.g. the HTTP method */
		private final String prefix;
		private final String name;
		private final Status status;
		private final boolean rated;
		private final List<Group> groups = new ArrayList<>();

		Card(String kind, String prefix, String name, Status status, boolean rated) {
			this.kind = kind;
			this.prefix = prefix;
			this.name = name;
			this.status = status;
			this.rated = rated;
		}

		public String getTitle() {
			return prefix + name;
		}

		Group group(String title) {
			for (Group group : groups) {
				if (group.getTitle().equals(title)) {
					return group;
				}
			}
			Group group = new Group(title);
			groups.add(group);
			return group;
		}

		public Stream<Row> rows() {
			return groups.stream().flatMap(g -> g.getRows().stream());
		}

		public long count(Severity severity) {
			return rows().filter(r -> r.getSeverity() == severity).count();
		}

		public long count(Status rowStatus) {
			return rows().filter(r -> r.getStatus() == rowStatus).count();
		}

		public Severity getSeverity() {
			return rows().map(Row::getSeverity).max(Severity::compareTo).orElse(Severity.NOT_RATED);
		}
	}

	@Getter
	public static class Group {
		private final String title;
		private final List<Row> rows = new ArrayList<>();

		Group(String title) {
			this.title = title;
		}
	}

	@Getter
	public static class Row {
		/** what has changed, e.g. property, response, description */
		private final String noun;
		/** where it has changed, e.g. 200 › application/json › name.maxLength */
		private final String member;
		private final Status status;
		private final Severity severity;
		private final List<ApiCompatibilityChange> changes;
		/** true for a part of the specification with own attributes, false for a single value */
		private final boolean element;
		private final List<String> oldLines;
		private final List<String> newLines;
		/** true if this is the change of the definition of a component, which is rated where the component is used */
		private final boolean component;
		/** the places where the changed component is used, the most severe ones first */
		private final List<Usage> usages;

		Row(String noun, String member, Status status, boolean rated, List<ApiCompatibilityChange> changes, boolean element,
			List<String> oldLines, List<String> newLines) {
			this.noun = noun;
			this.member = member;
			this.status = status;
			this.changes = changes;
			this.element = element;
			this.oldLines = oldLines;
			this.newLines = newLines;
			this.severity = rated && !changes.isEmpty() ? toSeverity(changes) : Severity.NOT_RATED;
			this.component = false;
			this.usages = Collections.emptyList();
		}

		/** Creates the change of a component from the same change at the places where the component is used. */
		private Row(Row row, List<Usage> usages, Severity severityWithoutUsage) {
			this.noun = row.noun;
			this.member = row.member;
			this.status = row.status;
			this.changes = Collections.emptyList();
			this.element = row.element;
			this.oldLines = row.oldLines;
			this.newLines = row.newLines;
			this.component = true;
			this.usages = new ArrayList<>(usages);
			this.usages.sort(Comparator.comparing((Usage u) -> u.getRow().getSeverity()).reversed());
			this.severity = this.usages.isEmpty() ? severityWithoutUsage : this.usages.get(0).getRow().getSeverity();
		}

		Row asComponent(List<Usage> usagesOfRow, Severity severityWithoutUsage) {
			return new Row(this, usagesOfRow, severityWithoutUsage);
		}

		private static Severity toSeverity(List<ApiCompatibilityChange> changes) {
			if (changes.stream().anyMatch(c -> !c.isBackwardCompatible())) {
				return Severity.BACKWARD_INCOMPATIBLE;
			}
			if (changes.stream().anyMatch(c -> !c.isForwardCompatible())) {
				return Severity.FORWARD_INCOMPATIBLE;
			}
			return Severity.COMPATIBLE;
		}
	}

	/** A place where a component is used. */
	@Getter
	public static class Usage {
		/** title of the card, e.g. GET /pets */
		private final String title;
		/** place within the card, e.g. Responses › 200 › application/json */
		private final String place;
		/** the change at this place */
		private final Row row;

		Usage(String title, String place, Row row) {
			this.title = title;
			this.place = place;
			this.row = row;
		}
	}
}
