package jopenapicmp.cmp.compat;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ApiCompatibilityCheck;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.output.html.HtmlReportModelBuilder;
import jopenapicmp.util.TestUtil;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static jopenapicmp.cmp.ApiCompatibilityChange.*;
import static org.assertj.core.api.Assertions.assertThat;

class PathCompatibilityCheckTest {
	private static final String STRING = "{type: string}";

	@Test
	void pathsAndOperations() {
		assertThat(changes(path("/a", "{get: {operationId: a}}"), path("/b", "{get: {operationId: a}}")))
			.containsExactlyInAnyOrder(PATH_REMOVED, PATH_ADDED);
		assertThat(changes(path("/a", "{get: {operationId: a}}"), path("/a", "{put: {operationId: a}}")))
			.containsExactlyInAnyOrder(OPERATION_REMOVED, OPERATION_ADDED);
		assertThat(changes(path("/a", "{get: {operationId: a}}"), path("/a", "{get: {operationId: a}}"))).isEmpty();
	}

	@Test
	void parameters() {
		String none = get("parameters: []");
		String optional = get("parameters: [{name: p, in: query}]");
		String required = get("parameters: [{name: p, in: query, required: true}]");
		assertThat(changes(none, optional)).containsExactly(PARAMETER_ADDED);
		assertThat(changes(none, required)).containsExactly(PARAMETER_REQUIRED_ADDED);
		assertThat(changes(optional, none)).containsExactly(PARAMETER_REMOVED);
		assertThat(changes(optional, required)).containsExactly(PARAMETER_BECAME_REQUIRED);
		assertThat(changes(required, optional)).containsExactly(PARAMETER_BECAME_OPTIONAL);
	}

	@Test
	void parametersOfPath() {
		assertThat(changes(path("/a", "{parameters: []}"), path("/a", "{parameters: [{name: p, in: query, required: true}]}")))
			.containsExactly(PARAMETER_REQUIRED_ADDED);
	}

	@Test
	void requestBody() {
		String none = get("operationId: a");
		String optional = get("operationId: a, requestBody: {description: d}");
		String required = get("operationId: a, requestBody: {description: d, required: true}");
		assertThat(changes(none, optional)).containsExactly(REQUEST_BODY_ADDED);
		assertThat(changes(none, required)).containsExactly(REQUEST_BODY_REQUIRED_ADDED);
		assertThat(changes(required, none)).containsExactly(REQUEST_BODY_REMOVED);
		assertThat(changes(optional, required)).containsExactly(REQUEST_BODY_BECAME_REQUIRED);
		assertThat(changes(required, optional)).containsExactly(REQUEST_BODY_BECAME_OPTIONAL);
	}

	@Test
	void responsesAndMediaTypes() {
		assertThat(changes(get("responses: {'200': {description: d}}"), get("responses: {'201': {description: d}}")))
			.containsExactlyInAnyOrder(RESPONSE_REMOVED, RESPONSE_ADDED);
		assertThat(changes(get("responses: {'200': {content: {a/a: {}}}}"), get("responses: {'200': {content: {b/b: {}}}}")))
			.containsExactlyInAnyOrder(MEDIA_TYPE_REMOVED, MEDIA_TYPE_ADDED);
	}

	@Test
	void schemaOfRequestAndResponseIsRatedInOppositeDirections() {
		String oldSchema = "{properties: {gone: " + STRING + ", s: {type: string, minLength: 2, maxLength: 5}}}";
		String newSchema = "{required: [s], properties: {s: {type: string, minLength: 1, maxLength: 6}}}";
		assertThat(changes(request(oldSchema), request(newSchema))).containsExactlyInAnyOrder(
			SCHEMA_PROPERTY_REMOVED, SCHEMA_PROPERTY_REQUIRED_ADDED, SCHEMA_MIN_LENGTH_DECREASED, SCHEMA_MAX_LENGTH_INCREASED);
		assertThat(changes(response(oldSchema), response(newSchema))).containsExactlyInAnyOrder(
			RESPONSE_PROPERTY_REMOVED, RESPONSE_PROPERTY_REQUIRED_ADDED, RESPONSE_MIN_LENGTH_DECREASED, RESPONSE_MAX_LENGTH_INCREASED);
		assertThat(changes(response(newSchema), response(oldSchema))).containsExactlyInAnyOrder(
			SCHEMA_PROPERTY_ADDED, RESPONSE_PROPERTY_REQUIRED_REMOVED, RESPONSE_MIN_LENGTH_INCREASED, RESPONSE_MAX_LENGTH_DECREASED);
	}

	@Test
	void minimumMaximumAndEnum() {
		String oldSchema = "{properties: {n: {minimum: 2, maximum: 5}, e: {enum: [A, B]}}}";
		String newSchema = "{properties: {n: {minimum: 1, maximum: 6}, e: {enum: [A, C]}}}";
		assertThat(changes(request(oldSchema), request(newSchema))).containsExactlyInAnyOrder(
			SCHEMA_MINIMUM_DECREASED, SCHEMA_MAXIMUM_INCREASED, SCHEMA_ENUM_VALUE_REMOVED, SCHEMA_ENUM_VALUE_ADDED);
		assertThat(changes(response(oldSchema), response(newSchema))).containsExactlyInAnyOrder(
			RESPONSE_MINIMUM_DECREASED, RESPONSE_MAXIMUM_INCREASED, RESPONSE_ENUM_VALUE_REMOVED, RESPONSE_ENUM_VALUE_ADDED);
		assertThat(changes(request(newSchema), request(oldSchema))).contains(SCHEMA_MINIMUM_INCREASED, SCHEMA_MAXIMUM_DECREASED);
		assertThat(changes(response(newSchema), response(oldSchema))).contains(RESPONSE_MINIMUM_INCREASED, RESPONSE_MAXIMUM_DECREASED);
	}

	@Test
	void listOfTypes() {
		String single = "{type: string}";
		String nullable = "{type: [string, 'null']}";
		assertThat(changes(request(single), request(nullable))).containsExactly(SCHEMA_TYPE_EXTENDED);
		assertThat(changes(request(nullable), request(single))).containsExactly(SCHEMA_TYPE_RESTRICTED);
		assertThat(changes(response(single), response(nullable))).containsExactly(RESPONSE_TYPE_EXTENDED);
		assertThat(changes(response(nullable), response(single))).containsExactly(RESPONSE_TYPE_RESTRICTED);
		assertThat(changes(response(nullable), response("{type: ['null', string]}"))).isEmpty();
		assertThat(changes(response(nullable), response("{type: integer}"))).containsExactly(SCHEMA_TYPE_CHANGED);
	}

	@Test
	void fractionsAndLargeNumbers() {
		assertThat(changes(request("{maximum: 0.5}"), request("{maximum: 0.9}"))).containsExactly(SCHEMA_MAXIMUM_INCREASED);
		assertThat(changes(request("{maximum: 9999999999}"), request("{maximum: 9999999998}"))).containsExactly(SCHEMA_MAXIMUM_DECREASED);
		assertThat(changes(request("{maximum: 5}"), request("{maximum: 5.0}"))).isEmpty();
		assertThat(changes(request("{maxLength: 9999999999}"), request("{maxLength: 5}"))).containsExactly(SCHEMA_MAX_LENGTH_DECREASED);
	}

	@Test
	void schemaOfItemsAndAllOf() {
		String oldSchema = "{type: array, items: {allOf: [{properties: {a: " + STRING + "}}, {type: object}]}}";
		String newSchema = "{type: array, items: {allOf: [{properties: {}}, {type: object}]}}";
		assertThat(changes(response(oldSchema), response(newSchema))).containsExactly(RESPONSE_PROPERTY_REMOVED);
		assertThat(changes(response(oldSchema), response(oldSchema))).isEmpty();
	}

	private static String path(String path, String item) {
		return "openapi: 3.0.0\npaths:\n  " + path + ": " + item + "\n";
	}

	private static String get(String operation) {
		return path("/a", "{get: {" + operation + "}}");
	}

	private static String request(String schema) {
		return get("requestBody: {content: {a/a: {schema: " + schema + "}}}");
	}

	private static String response(String schema) {
		return get("responses: {'200': {content: {a/a: {schema: " + schema + "}}}}");
	}

	private static List<ApiCompatibilityChange> changes(String oldYaml, String newYaml) {
		ObjectDiff diff = new ApiCompatibilityCheck().check(TestUtil.compareOpenApiYaml(oldYaml, newYaml));
		return HtmlReportModelBuilder.build(diff).rows().flatMap(r -> r.getChanges().stream()).distinct().collect(Collectors.toList());
	}
}
