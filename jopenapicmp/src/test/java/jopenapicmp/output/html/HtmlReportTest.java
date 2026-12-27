package jopenapicmp.output.html;

import jopenapicmp.cmp.ApiCompatibilityCheck;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.output.OutputProcessor;
import jopenapicmp.output.StdoutOutputSink;
import jopenapicmp.output.html.HtmlReport.Card;
import jopenapicmp.output.html.HtmlReport.Row;
import jopenapicmp.output.html.HtmlReport.SemverLevel;
import jopenapicmp.output.html.HtmlReport.Severity;
import jopenapicmp.util.TestUtil;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class HtmlReportTest {
	private static final Path RESOURCES = Paths.get(System.getProperty("user.dir"), "src", "test", "resources");

	@Test
	void openApiReport() throws IOException {
		HtmlReport report = HtmlReportModelBuilder.build(openApi("openapi_report_old.yaml", "openapi_report_new.yaml"));

		assertThat(report.getCards()).extracting(Card::getTitle).containsExactly("Info", "Servers", "GET /gone", "GET /new", "POST /new",
			"GET /orders", "POST /orders", "DELETE /orders", "PATCH /orders", "components › schemas › Order");
		assertThat(report.getSemverLevel()).isEqualTo(SemverLevel.MAJOR);
		assertThat(report.count(Severity.BACKWARD_INCOMPATIBLE)).isEqualTo(14);
		assertThat(report.count(Severity.FORWARD_INCOMPATIBLE)).isEqualTo(5);
		Card orders = report.getCards().get(5);
		assertThat(orders.getGroups()).extracting(HtmlReport.Group::getTitle).containsExactly("Operation", "Parameters", "Responses");
		assertThat(orders.rows()).extracting(Row::getMember)
			.contains("limit (query) › required", "200 › application/json[].id.maxLength", "200 › application/json[].note", "deprecated");
		Card component = report.getCards().get(9);
		assertThat(component.isRated()).isFalse();
		assertThat(severity(report, component.getTitle(), "id.maxLength")).isEqualTo(Severity.BACKWARD_INCOMPATIBLE);
		assertThat(component.rows()).allMatch(Row::isComponent);
	}

	@Test
	void changesOfSchemas() throws IOException {
		HtmlReport report = HtmlReportModelBuilder.build(openApi("openapi_old.yaml", "openapi_new.yaml"));

		assertThat(report.getSemverLevel()).isEqualTo(SemverLevel.MAJOR);
		assertThat(severity(report, "GET /pets", "default › text/html › code.maximum")).isEqualTo(Severity.BACKWARD_INCOMPATIBLE);
		assertThat(severity(report, "GET /pets", "default › text/html › description")).isEqualTo(Severity.FORWARD_INCOMPATIBLE);
		assertThat(severity(report, "GET /pets", "default › text/html › required › description")).isEqualTo(Severity.FORWARD_INCOMPATIBLE);
		assertThat(severity(report, "GET /pets", "200 › */*[].status.enum › reserved")).isEqualTo(Severity.BACKWARD_INCOMPATIBLE);
		assertThat(severity(report, "GET /pets", "200 › */*[].status.enum › sold")).isEqualTo(Severity.FORWARD_INCOMPATIBLE);
		assertThat(severity(report, "GET /pets", "status (query) › enum › reserved")).isEqualTo(Severity.FORWARD_INCOMPATIBLE);
		assertThat(severity(report, "GET /pets", "status (query) › enum › sold")).isEqualTo(Severity.BACKWARD_INCOMPATIBLE);
		assertThat(severity(report, "Info", "contact › email")).isEqualTo(Severity.NOT_RATED);
	}

	private static Severity severity(HtmlReport report, String card, String member) {
		return row(report, card, member).getSeverity();
	}

	private static Row row(HtmlReport report, String card, String member) {
		return report.getCards().stream().filter(c -> c.getTitle().equals(card)).flatMap(Card::rows)
			.filter(r -> r.getMember().equals(member)).findFirst().orElseThrow();
	}

	@Test
	void asyncApiReport() throws IOException {
		ObjectDiff diff = new ApiCompatibilityCheck().check(TestUtil.compareAsyncApiYaml(read("old_2.6.0.yaml"), read("new_2.6.0.yaml")));
		HtmlReport report = HtmlReportModelBuilder.build(diff);

		assertThat(report.getSpecification()).isEqualTo("AsyncAPI");
		assertThat(report.getCards()).extracting(Card::getTitle).containsExactly("Info", "Servers", "userSignedUp", "components › schemas › Category");
		assertThat(report.getCards().get(2).getGroups()).extracting(HtmlReport.Group::getTitle).containsExactly("Subscribe");
		assertThat(report.getSemverLevel()).isEqualTo(SemverLevel.MINOR);
	}

	@Test
	void componentsShowRatingOfUsages() throws IOException {
		HtmlReport report = HtmlReportModelBuilder.build(openApi("openapi_old.yaml", "openapi_new.yaml"));

		Row reserved = row(report, "components › schemas › PetStatus", "enum › reserved");
		assertThat(reserved.getSeverity()).isEqualTo(Severity.BACKWARD_INCOMPATIBLE);
		assertThat(reserved.getUsages()).extracting(u -> u.getTitle() + ": " + u.getPlace() + " " + u.getRow().getSeverity()).containsExactly(
			"GET /pets: Responses › 200 › */*[].status BACKWARD_INCOMPATIBLE", "GET /pets: Parameters › status (query) FORWARD_INCOMPATIBLE");
		assertThat(severity(report, "components › schemas › Pet", "status.enum › sold")).isEqualTo(Severity.FORWARD_INCOMPATIBLE);
		assertThat(severity(report, "components › schemas › ErrorModel", "code.maximum")).isEqualTo(Severity.BACKWARD_INCOMPATIBLE);
		assertThat(report.getCards().stream().filter(c -> c.getName().equals("Cat")).findFirst().orElseThrow().getSeverity()).isEqualTo(Severity.NOT_USED);
		assertThat(report.count(Severity.BACKWARD_INCOMPATIBLE)).isEqualTo(3);
		assertThat(report.count(Severity.NOT_USED)).isZero();
	}

	@Test
	void componentsWithoutKnownUsage() {
		String yaml = "openapi: 3.0.0\npaths: {/%s: {get: {parameters: [{$ref: '#/components/parameters/P'}], responses: {'200': {content: {a/a: {schema: {$ref: '#/components/schemas/S'}}}}}}}}\n" +
			"components: {parameters: {P: {name: p, description: %s}}, schemas: {S: {type: %s}, Alias: {$ref: '#/components/schemas/S'}, Unused: {type: %s}}}\n";
		HtmlReport report = HtmlReportModelBuilder.build(TestUtil.compareOpenApiYaml(
			String.format(yaml, "a", "a", "string", "string"), String.format(yaml, "b", "b", "integer", "integer")));

		// used by a removed and a new operation only
		assertThat(severity(report, "components › schemas › S", "type")).isEqualTo(Severity.NOT_RATED);
		assertThat(severity(report, "components › schemas › Alias", "type")).isEqualTo(Severity.NOT_RATED);
		assertThat(severity(report, "components › parameters › P", "description")).isEqualTo(Severity.NOT_RATED);
		assertThat(severity(report, "components › schemas › Unused", "type")).isEqualTo(Severity.NOT_USED);
	}

	@Test
	void securityAndScopes() {
		String oldYaml = "openapi: 3.0.0\n" +
			"paths: {/a: {get: {security: [{oauth: [write, read]}, {key: []}, {}]}}}\n" +
			"components: {securitySchemes: {oauth: {type: oauth2, flows: {implicit: {scopes: {read: Read, write: Write, gone: Gone}}}}}}\n";
		String newYaml = "openapi: 3.0.0\n" +
			"paths: {/a: {get: {security: [{oauth: [read, write]}, {key: [], other: []}, {}]}}}\n" +
			"components: {securitySchemes: {oauth: {type: oauth2, flows: {implicit: {scopes: {read: Read all, write: Write, added: Added}}}}}}\n";
		ObjectDiff diff = TestUtil.compareOpenApiYaml(oldYaml, newYaml);

		HtmlReport report = HtmlReportModelBuilder.build(diff);
		assertThat(report.rows().map(r -> r.getStatus() + " " + r.getMember())).containsExactly(
			"REMOVED security › key: []", "NEW security › {key: [], other: []}",
			"NEW flows › implicit › scope added", "REMOVED flows › implicit › scope gone", "MODIFIED flows › implicit › scope read");

		StdoutOutputSink sink = new StdoutOutputSink();
		new OutputProcessor(sink).process(diff);
		assertThat(sink.toString()).contains("- oauth: [read, write] # ===", "- key: [] # ---", "read: Read all # *** old: Read", "gone: Gone # ---");
	}

	@Test
	void exclusiveLimitsExamplesAndGlobalSecurity() {
		String yaml = "openapi: 3.0.0\nsecurity: [{%s: []}]\npaths: {/a: {get: {responses: {'200': {content: {" +
			"a/a: {example: %s, schema: {exclusiveMinimum: %s}}, b/b: {example: {id: 1}}}}}}}}\n";
		ObjectDiff diff = TestUtil.compareOpenApiYaml(String.format(yaml, "a", "foo", "true"), String.format(yaml, "b", "bar", "2.5"));

		assertThat(HtmlReportModelBuilder.build(diff).rows().map(r -> r.getOldLines() + " " + r.getNewLines())).containsExactlyInAnyOrder(
			"[example: foo] [example: bar]", "[security:,   - a: []] []", "[] [security:,   - b: []]", "[exclusiveMinimum: true] [exclusiveMinimum: 2.5]");
	}

	@Test
	void semverLevelWithoutNewElements() {
		String yaml = "openapi: 3.0.0\ninfo: {title: a}\n";
		assertThat(HtmlReportModelBuilder.build(TestUtil.compareOpenApiYaml(yaml, yaml)).getSemverLevel()).isEqualTo(SemverLevel.NONE);
		assertThat(HtmlReportModelBuilder.build(TestUtil.compareOpenApiYaml(yaml, yaml.replace("title: a", "title: b"))).getSemverLevel())
			.isEqualTo(SemverLevel.PATCH);
	}

	@Test
	void linksAndIdsOfHtml() throws IOException {
		String html = HtmlReportRenderer.render(openApi("openapi_report_old.yaml", "openapi_report_new.yaml"), "old.yaml", "new.yaml");

		List<String> ids = find(html, " id=\"([^\"]+)\"");
		assertThat(ids).doesNotHaveDuplicates();
		assertThat(new HashSet<>(ids)).containsAll(find(html, "href=\"#([^\"]+)\""));
		assertThat(html).contains("<code>old.yaml</code>", "Semver: major", "<span class=\"tag\">PATH_REMOVED</span>");
		assertThat(html).contains("description: List <del>all</del> &lt;b&gt;orders&lt;/b&gt;");
		assertThat(html).doesNotContain("<b>orders</b>").doesNotContain("id=\"japicmp");
	}

	@Test
	void valuesAreEscaped() {
		String attack = "\"><script>alert(1)</script>";
		String oldYaml = "openapi: 3.0.0\npaths: {}\n";
		String newYaml = "openapi: 3.0.0\ninfo: {title: '" + attack + "'}\npaths: {'/" + attack + "': {get: {summary: '" + attack + "'}}}\n";

		String html = HtmlReportRenderer.render(TestUtil.compareOpenApiYaml(oldYaml, newYaml), attack, attack);

		assertThat(html).doesNotContain("<script>alert").contains("&quot;&gt;&lt;script&gt;alert(1)");
	}

	@Test
	void yamlOutputContainsRulesOfOpenApi() throws IOException {
		StdoutOutputSink sink = new StdoutOutputSink();
		new OutputProcessor(sink).process(openApi("openapi_report_old.yaml", "openapi_report_new.yaml"));

		assertThat(sink.toString())
			.contains("delete: # !---, compatibility change: OPERATION_REMOVED")
			.contains("deprecated: true # *** old: false")
			.contains("required: true # !*** old: false, compatibility change: REQUEST_BODY_BECAME_REQUIRED");
	}

	private static ObjectDiff openApi(String oldFile, String newFile) throws IOException {
		return new ApiCompatibilityCheck().check(TestUtil.compareOpenApiYaml(read(oldFile), read(newFile)));
	}

	private static String read(String file) throws IOException {
		return Files.readString(RESOURCES.resolve(file));
	}

	private static List<String> find(String html, String regex) {
		List<String> found = new ArrayList<>();
		Matcher matcher = Pattern.compile(regex).matcher(html);
		while (matcher.find()) {
			found.add(matcher.group(1));
		}
		return found;
	}
}
