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

	@Test
	void introducedAndRemovedLimits() {
		String none = "{type: string}";
		String limited = "{type: string, minLength: 1, maxLength: 5, minItems: 1, maxItems: 5, minimum: 1, maximum: 5}";
		assertThat(changes(request(none), request(limited))).containsExactlyInAnyOrder(SCHEMA_MIN_LENGTH_INCREASED, SCHEMA_MAX_LENGTH_DECREASED,
			SCHEMA_MIN_ITEMS_INCREASED, SCHEMA_MAX_ITEMS_DECREASED, SCHEMA_MINIMUM_INCREASED, SCHEMA_MAXIMUM_DECREASED);
		assertThat(changes(response(limited), response(none))).containsExactlyInAnyOrder(RESPONSE_MIN_LENGTH_DECREASED, RESPONSE_MAX_LENGTH_INCREASED,
			RESPONSE_MIN_ITEMS_DECREASED, RESPONSE_MAX_ITEMS_INCREASED, RESPONSE_MINIMUM_DECREASED, RESPONSE_MAXIMUM_INCREASED);
		assertThat(changes(request(none), request("{type: string, minLength: 0}"))).isEmpty();
	}

	@Test
	void introducedAndRemovedEnum() {
		String none = "{type: string}";
		String limited = "{type: string, enum: [A, B]}";
		assertThat(changes(request(none), request(limited))).containsExactly(SCHEMA_ENUM_ADDED);
		assertThat(changes(request(limited), request(none))).containsExactly(SCHEMA_ENUM_REMOVED);
		assertThat(changes(response(none), response(limited))).containsExactly(RESPONSE_ENUM_ADDED);
		assertThat(changes(response(limited), response(none))).containsExactly(RESPONSE_ENUM_REMOVED);
	}

	@Test
	void nullAsValueOfEnum() {
		assertThat(changes(request("{enum: [null, A]}"), request("{enum: [A, B]}"))).containsExactlyInAnyOrder(SCHEMA_ENUM_VALUE_REMOVED, SCHEMA_ENUM_VALUE_ADDED);
		assertThat(changes(request("{enum: [A, null]}"), request("{enum: [null, A]}"))).isEmpty();
	}

	@Test
	void introducedType() {
		assertThat(changes(request("{description: d}"), request("{description: d, type: string}"))).containsExactly(SCHEMA_TYPE_RESTRICTED);
		assertThat(changes(response("{description: d, type: string}"), response("{description: d}"))).containsExactly(RESPONSE_TYPE_EXTENDED);
		assertThat(changes(request("{properties: {a: {type: string}}}"), request("{type: object, properties: {a: {type: string}}}"))).isEmpty();
	}

	@Test
	void nullable() {
		String nullable = "{type: string, nullable: true}";
		assertThat(changes(request("{type: string}"), request(nullable))).containsExactly(SCHEMA_TYPE_EXTENDED);
		assertThat(changes(response("{type: string}"), response(nullable))).containsExactly(RESPONSE_TYPE_EXTENDED);
		assertThat(changes(response(nullable), response("{type: string}"))).containsExactly(RESPONSE_TYPE_RESTRICTED);
		assertThat(changes(response(nullable), response("{type: [string, 'null']}"))).isEmpty();
	}

	@Test
	void patternAndFormat() {
		String none = "{type: string}";
		assertThat(changes(request(none), request("{type: string, pattern: a}"))).containsExactly(SCHEMA_PATTERN_ADDED);
		assertThat(changes(response("{type: string, pattern: a}"), response(none))).containsExactly(RESPONSE_PATTERN_REMOVED);
		assertThat(changes(response("{type: string, pattern: a}"), response("{type: string, pattern: b}"))).containsExactly(SCHEMA_PATTERN_CHANGED);
		assertThat(changes(request(none), request("{type: string, format: date}"))).containsExactly(SCHEMA_FORMAT_RESTRICTED);
		assertThat(changes(response("{type: string, format: date}"), response(none))).containsExactly(RESPONSE_FORMAT_EXTENDED);
		assertThat(changes(request("{type: string, format: date}"), request("{type: string, format: uuid}"))).containsExactly(SCHEMA_FORMAT_CHANGED);
		assertThat(changes(request("{type: integer, format: int32}"), request("{type: integer, format: int64}"))).containsExactly(SCHEMA_FORMAT_EXTENDED);
		assertThat(changes(response("{type: integer, format: int32}"), response("{type: integer, format: int64}"))).containsExactly(RESPONSE_FORMAT_EXTENDED);
		assertThat(changes(request("{type: number, format: double}"), request("{type: number, format: float}"))).containsExactly(SCHEMA_FORMAT_RESTRICTED);
	}

	@Test
	void alternatives() {
		String components = "components: {schemas: {A: {type: object, properties: {a: %s}}, B: {type: object, properties: {b: {type: string}}}, C: {type: object}}}\n";
		String string = String.format(components, STRING);
		String a = "{$ref: '#/components/schemas/A'}";
		String b = "{$ref: '#/components/schemas/B'}";
		String c = "{$ref: '#/components/schemas/C'}";
		for (String name : List.of("oneOf", "anyOf")) {
			String ab = "{" + name + ": [" + a + ", " + b + "]}";
			String onlyB = "{" + name + ": [" + b + "]}";
			String bc = "{" + name + ": [" + b + ", " + c + "]}";
			assertThat(changes(request(ab) + string, request(onlyB) + string)).containsExactly(SCHEMA_ALTERNATIVE_REMOVED);
			assertThat(changes(request(onlyB) + string, request(ab) + string)).containsExactly(SCHEMA_ALTERNATIVE_ADDED);
			assertThat(changes(response(ab) + string, response(onlyB) + string)).containsExactly(RESPONSE_ALTERNATIVE_REMOVED);
			assertThat(changes(response(ab) + string, response(bc) + string)).containsExactlyInAnyOrder(RESPONSE_ALTERNATIVE_REMOVED, RESPONSE_ALTERNATIVE_ADDED);
			assertThat(changes(response(ab) + string, response(ab) + String.format(components, "{type: integer}"))).containsExactly(SCHEMA_TYPE_CHANGED);
			assertThat(changes(request("{description: d}") + string, request("{description: d, " + ab.substring(1)) + string)).containsExactly(SCHEMA_ALTERNATIVES_CHANGED);
		}
	}

	@Test
	void responseHeaders() {
		String none = get("responses: {'200': {description: d}}");
		String optional = get("responses: {'200': {description: d, headers: {X: {schema: {type: string}}}}}");
		String required = get("responses: {'200': {description: d, headers: {X: {required: true, schema: {type: integer}}}}}");
		assertThat(changes(none, optional)).containsExactly(RESPONSE_HEADER_ADDED);
		assertThat(changes(optional, none)).containsExactly(RESPONSE_HEADER_REMOVED);
		assertThat(changes(optional, required)).containsExactlyInAnyOrder(RESPONSE_HEADER_BECAME_REQUIRED, SCHEMA_TYPE_CHANGED);
		assertThat(changes(required, optional)).containsExactlyInAnyOrder(RESPONSE_HEADER_BECAME_OPTIONAL, SCHEMA_TYPE_CHANGED);
	}

	@Test
	void security() {
		String none = get("operationId: a");
		String key = get("operationId: a, security: [{key: []}]");
		String keyOrNothing = get("operationId: a, security: [{key: []}, {}]");
		String read = get("operationId: a, security: [{oauth: ['a:read']}]");
		String readWrite = get("operationId: a, security: [{oauth: ['a:write', 'a:read']}]");
		String keyAndRead = get("operationId: a, security: [{key: [], oauth: ['a:read']}]");
		assertThat(changes(none, key)).containsExactly(SECURITY_RESTRICTED);
		assertThat(changes(key, none)).containsExactly(SECURITY_RELAXED);
		assertThat(changes(none, keyOrNothing)).isEmpty();
		assertThat(changes(key, keyOrNothing)).containsExactly(SECURITY_RELAXED);
		assertThat(changes(key, read)).containsExactly(SECURITY_CHANGED);
		assertThat(changes(read, readWrite)).containsExactly(SECURITY_RESTRICTED);
		assertThat(changes(keyAndRead, read)).containsExactly(SECURITY_RELAXED);
	}

	@Test
	void securityOfWholeSpecification() {
		String inherits = get("operationId: a");
		String isPublic = get("operationId: a, security: []");
		String key = "security: [{key: []}]\n";
		assertThat(changes(inherits, inherits + key)).containsExactly(SECURITY_RESTRICTED);
		assertThat(changes(isPublic, isPublic + key)).isEmpty();
		assertThat(changes(isPublic + key, inherits + key)).containsExactly(SECURITY_RESTRICTED);
		assertThat(changes(inherits + key, get("operationId: a, security: [{key: []}]"))).isEmpty();
	}

	@Test
	void renamedPathParameters() {
		String item = "{parameters: [{name: %s, in: path, required: true}], get: {parameters: [{name: %s, in: path, required: true}, {name: x, in: query}]}}";
		String oldApi = path("'/a/{x}/{y}'", String.format(item, "x", "y"));
		assertThat(changes(oldApi, path("'/a/{y}/{z}'", String.format(item, "y", "z")))).containsExactly(PATH_PARAMETER_RENAMED);
		assertThat(changes(oldApi, path("'/a/{x}/b'", String.format(item, "x", "y")))).containsExactlyInAnyOrder(PATH_REMOVED, PATH_ADDED);
		String ambiguous = "openapi: 3.0.0\npaths: {'/a/{x}': {get: {operationId: a}}, '/a/{y}': {put: {operationId: b}}}\n";
		assertThat(changes(ambiguous, path("'/a/{z}'", "{get: {operationId: a}}"))).containsExactlyInAnyOrder(PATH_REMOVED, PATH_ADDED);
	}

	@Test
	void recursiveSchemas() {
		String api = "components: {schemas: {A: {type: object, properties: {b: {$ref: '#/components/schemas/B'}, self: {$ref: '#/components/schemas/A'}}},"
			+ " B: {type: object, properties: {v: {type: %s}, list: {type: array, items: {$ref: '#/components/schemas/A'}}}}}}\n";
		for (String name : List.of("A", "B")) {
			String response = response("{$ref: '#/components/schemas/" + name + "'}");
			assertThat(changes(response + String.format(api, "string"), response + String.format(api, "integer"))).containsExactly(SCHEMA_TYPE_CHANGED);
			assertThat(changes(response + String.format(api, "string"), response + String.format(api, "string"))).isEmpty();
		}
	}

	@Test
	void changeOfRecursiveSchemaIsFoundAtEachUsage() {
		// the graph of the schemas is A -> B -> C -> A and C -> D, only D has changed
		String api = "openapi: 3.0.0\npaths: {/a: {get: {responses: {'200': {content: {a/a: {schema: {$ref: '#/components/schemas/A'}}}}}}},"
			+ " /b: {get: {responses: {'200': {content: {a/a: {schema: {type: array, items: {$ref: '#/components/schemas/B'}}}}}}}},"
			+ " /c: {get: {responses: {'200': {content: {a/a: {schema: {$ref: '#/components/schemas/C'}}}}}}}}\n"
			+ "components: {schemas: {A: {properties: {b: {$ref: '#/components/schemas/B'}}}, B: {properties: {c: {$ref: '#/components/schemas/C'}}},"
			+ " C: {properties: {a: {$ref: '#/components/schemas/A'}, d: {$ref: '#/components/schemas/D'}}},"
			+ " D: {properties: {self: {$ref: '#/components/schemas/D'}, v: {type: %s}}}}}\n";
		ObjectDiff diff = new ApiCompatibilityCheck().check(TestUtil.compareOpenApiYaml(String.format(api, "string"), String.format(api, "integer")));
		assertThat(HtmlReportModelBuilder.build(diff).rows().filter(r -> !r.isComponent()).map(r -> r.getMember() + " " + r.getChanges()))
			.containsExactly("200 › a/a › b.c.d.v.type [SCHEMA_TYPE_CHANGED]", "200 › a/a[].c.d.v.type [SCHEMA_TYPE_CHANGED]", "200 › a/a › d.v.type [SCHEMA_TYPE_CHANGED]");
	}

	@Test
	void schemaBecomesRecursive() {
		String api = response("{$ref: '#/components/schemas/A'}") + "components: {schemas: {A: {type: object, properties: {v: {type: string}%s}}}}\n";
		assertThat(changes(String.format(api, ""), String.format(api, ", next: {$ref: '#/components/schemas/A'}"))).containsExactly(SCHEMA_PROPERTY_ADDED);
		assertThat(changes(String.format(api, ", next: {$ref: '#/components/schemas/A'}"), String.format(api, ""))).containsExactly(RESPONSE_PROPERTY_REMOVED);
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
