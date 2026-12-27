package jopenapicmp.output.html;

import jopenapicmp.JAsyncApiCmpTechnicalException;
import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.output.html.HtmlReport.Card;
import jopenapicmp.output.html.HtmlReport.Group;
import jopenapicmp.output.html.HtmlReport.Row;
import jopenapicmp.output.html.HtmlReport.Severity;
import jopenapicmp.output.html.HtmlReport.Status;
import jopenapicmp.output.html.HtmlReport.Usage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Renders the result of the comparison as a single HTML file without external dependencies.
 */
public class HtmlReportRenderer {
	private static final String TITLE = "jopenapicmp-Report";
	private static final String CHEVRON = "<svg class=\"chev\" viewBox=\"0 0 16 16\" aria-hidden=\"true\">"
		+ "<path d=\"M5 3l5 5-5 5\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"2\"/></svg>";

	/** the most severe ones are shown, a common component may be used by all operations */
	private static final int MAX_USAGES = 10;

	private final HtmlReport report;
	private final String oldName;
	private final String newName;
	private final ZonedDateTime created;
	private final StringBuilder sb = new StringBuilder();
	private final Set<String> usedIds = new HashSet<>();
	/** ids of the cards and rows */
	private final Map<Object, String> ids = new IdentityHashMap<>();

	HtmlReportRenderer(HtmlReport report, String oldName, String newName, ZonedDateTime created) {
		this.report = report;
		this.oldName = oldName;
		this.newName = newName;
		this.created = created;
	}

	/**
	 * @param objectDiff the result of the comparison, after the compatibility check
	 * @param oldName    name of the old version, e.g. its file name
	 * @param newName    name of the new version, e.g. its file name
	 * @return the HTML document
	 */
	public static String render(ObjectDiff objectDiff, String oldName, String newName) {
		return new HtmlReportRenderer(HtmlReportModelBuilder.build(objectDiff), oldName, newName, ZonedDateTime.now()).render();
	}

	String render() {
		assignIds();
		sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
			.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
			.append("<meta name=\"generator\" content=\"jopenapicmp\">\n")
			.append("<title>").append(TITLE).append("</title>\n")
			.append("<script>\n").append(resource("theme.js")).append("</script>\n")
			.append("<style>\n").append(resource("report.css")).append("</style>\n")
			.append("</head>\n<body class=\"jopenapicmp-page\">\n<div class=\"jopenapicmp\"><div class=\"wrap\">\n");
		header();
		summary();
		toolbar();
		index();
		sb.append("<main class=\"classes\" id=\"jopenapicmp-classes\">\n");
		report.getCards().forEach(this::card);
		sb.append("</main>\n");
		footer();
		sb.append("</div></div>\n<script>\n").append(resource("report.js")).append("</script>\n</body>\n</html>\n");
		return sb.toString();
	}

	private void assignIds() {
		for (Card card : report.getCards()) {
			String cardId = uniqueId(card.getTitle());
			ids.put(card, cardId);
			card.rows().forEach(row -> ids.put(row, uniqueId(cardId + "-" + (row.getMember().equals(card.getTitle()) ? row.getNoun() : row.getMember()))));
		}
	}

	private String uniqueId(String text) {
		String base = text.replaceAll("[^A-Za-z0-9_.]+", "-").replaceAll("^-|-$", "");
		if (base.isEmpty() || base.startsWith("jopenapicmp-")) {
			base = "c-" + base;
		}
		String id = base;
		for (int i = 2; !usedIds.add(id); i++) {
			id = base + "-" + i;
		}
		return id;
	}

	private void header() {
		sb.append("<header class=\"head\">\n<div class=\"headbar\"><span class=\"eyebrow\">jopenapicmp report</span>")
			.append("<button class=\"btn theme\" id=\"jopenapicmp-theme\" type=\"button\" hidden title=\"Switch between the light and the dark theme\">")
			.append("<span class=\"ico\" aria-hidden=\"true\">&#9790;</span> <span class=\"label\">Dark theme</span></button></div>\n")
			.append("<h1 class=\"title\">").append(TITLE).append("</h1>\n")
			.append("<div class=\"compare\"><code>").append(escape(oldName)).append("</code><span aria-hidden=\"true\">→</span><code>")
			.append(escape(newName)).append("</code></div>\n<div class=\"settings\">");
		setting("Created", created.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm xx", Locale.ROOT)));
		setting(report.getSpecification(), change(report.getOldSpecificationVersion(), report.getNewSpecificationVersion()));
		setting("API version", change(report.getOldApiVersion(), report.getNewApiVersion()));
		sb.append("</div>\n</header>\n\n");
	}

	private void setting(String name, String value) {
		sb.append("<span>").append(escape(name)).append(": <b>").append(escape(value)).append("</b></span>");
	}

	private static String change(String oldValue, String newValue) {
		String oldText = oldValue == null ? "n.a." : oldValue;
		String newText = newValue == null ? "n.a." : newValue;
		return oldText.equals(newText) ? newText : oldText + " → " + newText;
	}

	private void summary() {
		String level;
		String style;
		String text;
		switch (report.getSemverLevel()) {
			case MAJOR:
				level = "major";
				style = "major";
				text = "Backward incompatible changes. Increase the major version.";
				break;
			case MINOR:
				level = "minor";
				style = "minor";
				text = "No backward incompatible changes found. Increase the minor version.";
				break;
			case PATCH:
				level = "patch";
				style = "patch";
				text = "No incompatible changes and no new elements found. Increase the patch version.";
				break;
			default:
				level = "none";
				style = "patch";
				text = "No changes.";
		}
		if (report.getSemverLevel() != HtmlReport.SemverLevel.NONE && report.count(Severity.NOT_RATED) > 0) {
			text += " Changes that are not rated are not considered.";
		}
		sb.append("<section class=\"summary\" aria-label=\"Summary\">\n<div class=\"tile verdict ").append(style).append("\"><span class=\"n\">Semver: ")
			.append(level).append("</span><span class=\"l\">").append(text).append("</span></div>\n");
		tile("bin", Severity.BACKWARD_INCOMPATIBLE, "Backward incompatible");
		tile("src", Severity.FORWARD_INCOMPATIBLE, "Forward incompatible");
		tile("ok", Severity.COMPATIBLE, "Compatible changes");
		tile("info", Severity.NOT_RATED, "Not rated");
		sb.append("</section>\n\n");
	}

	private void tile(String style, Severity severity, String label) {
		String content = "<span class=\"n\">" + report.count(severity) + "</span><span class=\"l\">" + label + "</span>";
		String first = report.rows().filter(r -> !r.isComponent() && r.getSeverity() == severity).findFirst().map(ids::get).orElse(null);
		if (first == null) {
			sb.append("<div class=\"tile ").append(style).append("\">").append(content).append("</div>\n");
		} else {
			sb.append("<a class=\"tile ").append(style).append("\" href=\"#").append(first).append("\">").append(content).append("</a>\n");
		}
	}

	private void toolbar() {
		sb.append("<div class=\"toolbar\" id=\"jopenapicmp-toolbar\" hidden>\n")
			.append("\t<input id=\"jopenapicmp-q\" class=\"search\" type=\"search\" placeholder=\"Search path, schema, property or change&#8230;\" aria-label=\"Search\">\n")
			.append("\t<div class=\"seg\" role=\"group\" aria-label=\"Filter changes\">\n")
			.append("\t\t<button type=\"button\" data-f=\"all\" aria-pressed=\"true\">All</button>\n")
			.append("\t\t<button type=\"button\" data-f=\"breaking\" aria-pressed=\"false\">Breaking</button>\n")
			.append("\t\t<button type=\"button\" data-f=\"NEW\" aria-pressed=\"false\">New</button>\n")
			.append("\t\t<button type=\"button\" data-f=\"REMOVED\" aria-pressed=\"false\">Removed</button>\n")
			.append("\t\t<button type=\"button\" data-f=\"MODIFIED\" aria-pressed=\"false\">Modified</button>\n\t</div>\n")
			.append("\t<button class=\"btn\" id=\"jopenapicmp-expandAll\" type=\"button\">Expand all</button>\n")
			.append("\t<button class=\"btn\" id=\"jopenapicmp-collapseAll\" type=\"button\">Collapse all</button>\n")
			.append("\t<span class=\"result\" id=\"jopenapicmp-result\"></span>\n</div>\n")
			.append("<div class=\"legend\">\n")
			.append("\t").append(badge(Severity.BACKWARD_INCOMPATIBLE, "Backward")).append(" breaks existing clients or consumers\n")
			.append("\t").append(badge(Severity.FORWARD_INCOMPATIBLE, "Forward")).append(" breaks new clients or producers working with the old version\n")
			.append("\t").append(badge(Severity.COMPATIBLE, "Compatible")).append(" no incompatibility detected\n")
			.append("\t").append(badge(Severity.NOT_RATED, "Not rated")).append(" no rule for this change\n")
			.append("\t").append(badge(Severity.NOT_USED, "Not used")).append(" component that is not used by the specification\n</div>\n");
	}

	private void index() {
		sb.append("<details class=\"index\" id=\"jopenapicmp-toc\" open>\n<summary>All changed sections (").append(report.getCards().size())
			.append(")</summary>\n<nav class=\"idx\" aria-label=\"Section index\">\n");
		for (Card card : report.getCards()) {
			String title = escape(card.getTitle());
			sb.append("<a href=\"#").append(ids.get(card)).append("\" title=\"").append(title).append("\"><span class=\"dot ").append(dot(card))
				.append("\"></span><span>").append(title).append("</span></a>\n");
		}
		sb.append("</nav>\n</details>\n");
	}

	private static String dot(Card card) {
		switch (card.getSeverity()) {
			case BACKWARD_INCOMPATIBLE:
				return "bin";
			case FORWARD_INCOMPATIBLE:
				return "src";
			default:
				return card.getStatus() == Status.NEW ? "new" : "";
		}
	}

	private void card(Card card) {
		sb.append("<details class=\"cls\" id=\"").append(ids.get(card)).append("\" data-q=\"").append(query(card.getTitle())).append("\">\n<summary>")
			.append(CHEVRON).append(severityBadge(card.getSeverity()))
			.append("<span class=\"badge kind ").append(lower(card.getStatus())).append("\">").append(lower(card.getStatus()))
			.append(" <span class=\"ctype\">").append(escape(card.getKind())).append("</span></span>")
			.append("<span class=\"cname\"><span class=\"pkg\">").append(escape(card.getPrefix())).append("</span>").append(escape(card.getName())).append("</span>")
			.append("<span class=\"counts\">");
		countBadge(card, Severity.BACKWARD_INCOMPATIBLE, "backward");
		countBadge(card, Severity.FORWARD_INCOMPATIBLE, "forward");
		count(card, Status.NEW, "new");
		count(card, Status.MODIFIED, "changed");
		count(card, Status.REMOVED, "removed");
		sb.append("</span></summary>\n");
		for (Group group : card.getGroups()) {
			sb.append("<section class=\"group\"><h3 class=\"ghead\">").append(escape(group.getTitle())).append("<span class=\"gcount\">")
				.append(group.getRows().size()).append("</span></h3>\n");
			group.getRows().forEach(row -> row(card, row));
			sb.append("</section>\n");
		}
		sb.append("</details>\n");
	}

	private void countBadge(Card card, Severity severity, String label) {
		if (card.count(severity) > 0) {
			sb.append(badge(severity, card.count(severity) + " " + label));
		}
	}

	private void count(Card card, Status status, String label) {
		if (card.count(status) > 0) {
			sb.append("<span>").append(card.count(status)).append(" ").append(label).append("</span>");
		}
	}

	private void row(Card card, Row row) {
		String id = ids.get(row);
		String tags = Stream.concat(Stream.of(row), row.getUsages().stream().map(Usage::getRow))
			.flatMap(r -> r.getChanges().stream()).map(ApiCompatibilityChange::name).distinct().collect(Collectors.joining(" "));
		String verb = row.getStatus() == Status.MODIFIED ? "changed" : lower(row.getStatus());
		sb.append("<article class=\"change ").append(style(row.getSeverity())).append("\" id=\"").append(id)
			.append("\" data-status=\"").append(row.getStatus()).append("\" data-sev=\"").append(style(row.getSeverity()))
			.append(row.isComponent() ? "\" data-component=\"true" : "")
			.append("\" data-q=\"").append(query(card.getTitle() + " " + row.getMember() + " " + row.getNoun() + " " + tags)).append("\">\n<div class=\"crow\">")
			.append(severityBadge(row.getSeverity()))
			.append("<span class=\"badge kind ").append(lower(row.getStatus())).append("\">").append(verb).append(" ").append(escape(row.getNoun())).append("</span>")
			.append("<span class=\"member\">").append(escape(row.getMember())).append("</span>");
		row.getChanges().forEach(change -> sb.append("<span class=\"tag\">").append(change.name()).append("</span>"));
		sb.append("<span class=\"where\"><a href=\"#").append(id).append("\" aria-label=\"Link to this change\">#</a></span></div>\n")
			.append("<div class=\"diff\"><pre>");
		if (row.getOldLines().size() == 1 && row.getNewLines().size() == 1) {
			valueDiff(row.getOldLines().get(0), row.getNewLines().get(0));
		} else {
			lines(row.getOldLines(), "minus", "−");
			lines(row.getNewLines(), "plus", "+");
		}
		sb.append("</pre></div>\n");
		usages(row);
		sb.append("</article>\n");
	}

	private void usages(Row row) {
		if (row.getUsages().isEmpty()) {
			return;
		}
		sb.append("<ul class=\"usages\" aria-label=\"Rating where the component is used\">\n");
		row.getUsages().stream().limit(MAX_USAGES).forEach(usage -> {
			sb.append("<li><a href=\"#").append(ids.get(usage.getRow())).append("\">").append(escape(usage.getTitle() + ": " + usage.getPlace())).append("</a>")
				.append(severityBadge(usage.getRow().getSeverity()));
			usage.getRow().getChanges().forEach(change -> sb.append("<span class=\"tag\">").append(change.name()).append("</span>"));
			sb.append("</li>\n");
		});
		if (row.getUsages().size() > MAX_USAGES) {
			sb.append("<li>and ").append(row.getUsages().size() - MAX_USAGES).append(" more</li>\n");
		}
		sb.append("</ul>\n");
	}

	private void lines(List<String> lines, String style, String sign) {
		lines.forEach(line -> line(style, sign, escape(line)));
	}

	private void line(String style, String sign, String html) {
		sb.append("<span class=\"ln ").append(style).append("\"><span class=\"sig\">").append(sign).append("</span>").append(html).append("</span>");
	}

	/** Marks the words that differ between the two lines. */
	private void valueDiff(String oldLine, String newLine) {
		String[] oldWords = oldLine.split("(?<=\\s)|(?=\\s)");
		String[] newWords = newLine.split("(?<=\\s)|(?=\\s)");
		int max = Math.min(oldWords.length, newWords.length);
		int start = 0;
		while (start < max && oldWords[start].equals(newWords[start])) {
			start++;
		}
		int end = 0;
		while (end < max - start && oldWords[oldWords.length - 1 - end].equals(newWords[newWords.length - 1 - end])) {
			end++;
		}
		line("minus", "−", mark(oldWords, start, end, "del"));
		line("plus", "+", mark(newWords, start, end, "ins"));
	}

	private static String mark(String[] words, int start, int end, String element) {
		String changed = join(words, start, words.length - end);
		return join(words, 0, start) + (changed.isEmpty() ? "" : "<" + element + ">" + changed + "</" + element + ">") + join(words, words.length - end, words.length);
	}

	private static String join(String[] words, int from, int to) {
		StringBuilder joined = new StringBuilder();
		for (int i = from; i < to; i++) {
			joined.append(words[i]);
		}
		return escape(joined.toString());
	}

	private void footer() {
		long added = report.getCards().stream().filter(c -> c.getStatus() == Status.NEW).count();
		long removed = report.getCards().stream().filter(c -> c.getStatus() == Status.REMOVED).count();
		long modified = report.getCards().size() - added - removed;
		sb.append("<div class=\"empty\" id=\"jopenapicmp-empty\" hidden>No changes match this filter.</div>\n<p class=\"foot\">")
			.append(report.getCards().size()).append(" changed sections: ").append(added).append(" new, ").append(modified).append(" modified, ")
			.append(removed).append(" removed. Changes without a rule name are not covered by a compatibility rule. Components show the most severe rating of the places where they are used and are only counted there.</p>\n\n");
	}

	private static String severityBadge(Severity severity) {
		switch (severity) {
			case BACKWARD_INCOMPATIBLE:
				return badge(severity, "Backward incompatible");
			case FORWARD_INCOMPATIBLE:
				return badge(severity, "Forward incompatible");
			case NOT_RATED:
				return badge(severity, "Not rated");
			case NOT_USED:
				return badge(severity, "Not used");
			default:
				return "";
		}
	}

	private static String badge(Severity severity, String text) {
		String icon = "";
		switch (severity) {
			case BACKWARD_INCOMPATIBLE:
				icon = "✖";
				break;
			case FORWARD_INCOMPATIBLE:
				icon = "⚠";
				break;
			case COMPATIBLE:
				icon = "✓";
				break;
			default:
		}
		String iconHtml = icon.isEmpty() ? "" : "<span class=\"ico\">" + icon + "</span>";
		String style = severity == Severity.NOT_RATED || severity == Severity.NOT_USED ? "kind" : style(severity);
		return "<span class=\"badge " + style + "\">" + iconHtml + text + "</span>";
	}

	private static String style(Severity severity) {
		switch (severity) {
			case BACKWARD_INCOMPATIBLE:
				return "bin";
			case FORWARD_INCOMPATIBLE:
				return "src";
			case COMPATIBLE:
				return "ok";
			default:
				return "none";
		}
	}

	private static String lower(Status status) {
		return status.name().toLowerCase(Locale.ROOT);
	}

	private static String query(String text) {
		return escape(text.trim().toLowerCase(Locale.ROOT));
	}

	static String escape(String text) {
		return Objects.toString(text, "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
			.replace("\"", "&quot;").replace("'", "&#39;");
	}

	private static String resource(String name) {
		try (InputStream in = HtmlReportRenderer.class.getResourceAsStream("/jopenapicmp/html/" + name)) {
			if (in == null) {
				throw new JAsyncApiCmpTechnicalException("Missing resource: " + name);
			}
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new JAsyncApiCmpTechnicalException("Failed to read resource: " + name, e);
		}
	}
}
