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

	@Test
	void additionalProperties() {
		String open = "{type: object}";
		String typed = "{type: object, additionalProperties: {type: string}}";
		String closed = "{type: object, additionalProperties: false}";
		assertThat(changes(request(open), request(closed))).containsExactly(SCHEMA_ADDITIONAL_PROPERTIES_RESTRICTED);
		assertThat(changes(request(open), request(typed))).containsExactly(SCHEMA_ADDITIONAL_PROPERTIES_RESTRICTED);
		assertThat(changes(request(typed), request(closed))).containsExactly(SCHEMA_ADDITIONAL_PROPERTIES_RESTRICTED);
		assertThat(changes(request(closed), request(typed))).containsExactly(SCHEMA_ADDITIONAL_PROPERTIES_EXTENDED);
		assertThat(changes(response(open), response(closed))).containsExactly(RESPONSE_ADDITIONAL_PROPERTIES_RESTRICTED);
		assertThat(changes(response(closed), response(open))).containsExactly(RESPONSE_ADDITIONAL_PROPERTIES_ALLOWED);
		assertThat(changes(response(typed), response(open))).containsExactly(RESPONSE_ADDITIONAL_PROPERTIES_EXTENDED);
		assertThat(changes(response(typed), response("{type: object, additionalProperties: {type: integer}}"))).containsExactly(SCHEMA_TYPE_CHANGED);
		for (String unrestricted : List.of("true", "{}")) {
			assertThat(changes(request(open), request("{type: object, additionalProperties: " + unrestricted + "}"))).isEmpty();
		}
	}

	@Test
	void recursiveAdditionalProperties() {
		String api = response("{$ref: '#/components/schemas/A'}")
			+ "components: {schemas: {A: {type: object, properties: {v: {type: %s}}, additionalProperties: {$ref: '#/components/schemas/A'}}}}\n";
		assertThat(changes(String.format(api, "string"), String.format(api, "integer"))).containsExactly(SCHEMA_TYPE_CHANGED);
	}

	@Test
	void exclusiveLimits() {
		assertThat(changes(request("{minimum: 1}"), request("{minimum: 1, exclusiveMinimum: true}"))).containsExactly(SCHEMA_MINIMUM_INCREASED);
		assertThat(changes(response("{maximum: 1, exclusiveMaximum: true}"), response("{maximum: 1}"))).containsExactly(RESPONSE_MAXIMUM_INCREASED);
		assertThat(changes(request("{exclusiveMinimum: 1}"), request("{exclusiveMinimum: 5}"))).containsExactly(SCHEMA_MINIMUM_INCREASED);
		assertThat(changes(request("{exclusiveMaximum: 5}"), request("{maximum: 5}"))).containsExactly(SCHEMA_MAXIMUM_INCREASED);
		assertThat(changes(request("{minimum: 1, exclusiveMinimum: true}"), request("{exclusiveMinimum: 1.0}"))).isEmpty();
		assertThat(changes(request("{minimum: 5}"), request("{minimum: 5, exclusiveMinimum: 2}"))).isEmpty();
	}

	@Test
	void uniqueItemsNumberOfPropertiesAndMultipleOf() {
		String none = "{type: object}";
		String limited = "{type: object, uniqueItems: true, minProperties: 1, maxProperties: 5, multipleOf: 2}";
		assertThat(changes(request(none), request(limited))).containsExactlyInAnyOrder(
			SCHEMA_UNIQUE_ITEMS_ADDED, SCHEMA_MIN_PROPERTIES_INCREASED, SCHEMA_MAX_PROPERTIES_DECREASED, SCHEMA_MULTIPLE_OF_RESTRICTED);
		assertThat(changes(response(limited), response(none))).containsExactlyInAnyOrder(
			RESPONSE_UNIQUE_ITEMS_REMOVED, RESPONSE_MIN_PROPERTIES_DECREASED, RESPONSE_MAX_PROPERTIES_INCREASED, RESPONSE_MULTIPLE_OF_EXTENDED);
		assertThat(changes(request("{multipleOf: 2}"), request("{multipleOf: 4}"))).containsExactly(SCHEMA_MULTIPLE_OF_RESTRICTED);
		assertThat(changes(request("{multipleOf: 0.2}"), request("{multipleOf: 0.1}"))).containsExactly(SCHEMA_MULTIPLE_OF_EXTENDED);
		assertThat(changes(request("{multipleOf: 2}"), request("{multipleOf: 3}"))).containsExactly(SCHEMA_MULTIPLE_OF_CHANGED);
	}

	@Test
	void elementsOfAllOf() {
		String a = "{title: a, properties: {a: " + STRING + "}}";
		String b = "{title: b, properties: {b: " + STRING + "}, required: [b]}";
		String one = "{allOf: [" + a + "]}";
		String both = "{allOf: [" + a + ", " + b + "]}";
		assertThat(changes(request(one), request(both))).containsExactlyInAnyOrder(SCHEMA_PROPERTY_ADDED, SCHEMA_PROPERTY_REQUIRED_ADDED);
		assertThat(changes(response(one), response(both))).containsExactlyInAnyOrder(SCHEMA_PROPERTY_ADDED, RESPONSE_PROPERTY_REQUIRED_ADDED);
		assertThat(changes(response(both), response(one))).containsExactlyInAnyOrder(RESPONSE_PROPERTY_REMOVED, RESPONSE_PROPERTY_REQUIRED_REMOVED);
		assertThat(changes(request("{type: object}"), request("{type: object, allOf: [" + b + "]}")))
			.containsExactlyInAnyOrder(SCHEMA_PROPERTY_ADDED, SCHEMA_PROPERTY_REQUIRED_ADDED);
		// the property has already been required before
		assertThat(changes(request(both), request("{allOf: [" + a + ", " + b + ", {title: c, required: [b]}]}"))).isEmpty();
	}

	@Test
	void readOnlyWriteOnlyAndDiscriminator() {
		String none = "{required: [a], properties: {a: {type: string}}}";
		String readOnly = "{required: [a], properties: {a: {type: string, readOnly: true}}}";
		String writeOnly = "{required: [a], properties: {a: {type: string, writeOnly: true}}}";
		assertThat(changes(request(none), request(readOnly))).containsExactly(SCHEMA_PROPERTY_READ_ONLY_ADDED);
		assertThat(changes(request(readOnly), request(none))).containsExactlyInAnyOrder(SCHEMA_PROPERTY_READ_ONLY_REMOVED, SCHEMA_PROPERTY_REQUIRED_ADDED);
		assertThat(changes(response(none), response(readOnly))).isEmpty();
		assertThat(changes(response(none), response(writeOnly))).containsExactly(RESPONSE_PROPERTY_WRITE_ONLY_ADDED);
		assertThat(changes(response("{discriminator: {propertyName: a}}"), response("{discriminator: {propertyName: b}}"))).containsExactly(SCHEMA_DISCRIMINATOR_CHANGED);
	}

	@Test
	void serializationOfParametersAndHeaders() {
		String parameter = "parameters: [{name: p, in: query, schema: {type: %s}%s}]";
		String array = get(String.format(parameter, "array", ""));
		assertThat(changes(array, get(String.format(parameter, "array", ", explode: false")))).containsExactly(PARAMETER_SERIALIZATION_CHANGED);
		assertThat(changes(array, get(String.format(parameter, "array", ", style: pipeDelimited")))).containsExactly(PARAMETER_SERIALIZATION_CHANGED);
		assertThat(changes(array, get(String.format(parameter, "array", ", style: form, explode: true")))).isEmpty();
		assertThat(changes(get(String.format(parameter, "string", "")), get(String.format(parameter, "string", ", explode: false")))).isEmpty();
		assertThat(changes(get(String.format(parameter, "string", ", allowEmptyValue: true")), get(String.format(parameter, "string", ""))))
			.containsExactly(PARAMETER_EMPTY_VALUE_DISALLOWED);
		assertThat(changes(get("parameters: [{name: p, in: query}]"), get("parameters: [{name: p, in: header}]"))).containsExactly(PARAMETER_LOCATION_CHANGED);
		String header = "responses: {'200': {headers: {X: {schema: {type: array}%s}}}}";
		assertThat(changes(get(String.format(header, "")), get(String.format(header, ", explode: true")))).containsExactly(RESPONSE_HEADER_SERIALIZATION_CHANGED);
	}

	@Test
	void securitySchemes() {
		String api = get("operationId: a, security: [{s: []}]") + "components: {securitySchemes: {s: %s}}\n";
		String key = "{type: apiKey, in: header, name: K}";
		assertThat(changes(String.format(api, key), String.format(api, "{type: apiKey, in: header, name: L}"))).containsExactly(SECURITY_SCHEME_CHANGED);
		assertThat(changes(String.format(api, key), String.format(api, "{type: http, scheme: basic}"))).containsExactly(SECURITY_SCHEME_CHANGED);
		assertThat(changes(String.format(api, "{type: http, scheme: Bearer}"), String.format(api, "{type: http, scheme: bearer, bearerFormat: JWT}"))).isEmpty();
		String flow = "{type: oauth2, flows: {%s: {tokenUrl: '%s'}}}";
		String token = String.format(api, String.format(flow, "clientCredentials", "https://a"));
		assertThat(changes(token, String.format(api, String.format(flow, "clientCredentials", "https://b")))).containsExactly(SECURITY_SCHEME_CHANGED);
		assertThat(changes(token, String.format(api, String.format(flow, "password", "https://a")))).containsExactlyInAnyOrder(SECURITY_FLOW_REMOVED, SECURITY_FLOW_ADDED);
		// not used by any operation
		String unused = get("operationId: a") + "components: {securitySchemes: {s: %s}}\n";
		assertThat(changes(String.format(unused, key), String.format(unused, "{type: http, scheme: basic}"))).isEmpty();
	}

	@Test
	void callbacks() {
		String none = get("operationId: a");
		String api = get("operationId: a, callbacks: {c: {'{$request.body#/u}': {post: {%s}}}}");
		String request = String.format(api, "requestBody: {%s content: {a/a: {schema: {type: object, properties: {%s}}}}}");
		String response = String.format(api, "responses: {'200': {content: {a/a: {schema: {type: object, properties: {%s}}}}}}");
		String a = "a: {type: string}";
		assertThat(changes(none, String.format(request, "", a))).containsExactly(CALLBACK_ADDED);
		assertThat(changes(String.format(request, "", a), none)).containsExactly(CALLBACK_REMOVED);
		assertThat(changes(String.format(request, "", a), String.format(request, "", ""))).containsExactly(RESPONSE_PROPERTY_REMOVED);
		assertThat(changes(String.format(response, a), String.format(response, ""))).containsExactly(SCHEMA_PROPERTY_REMOVED);
		assertThat(changes(String.format(request, "required: true,", a), String.format(request, "", a))).containsExactly(CALLBACK_DATA_BECAME_OPTIONAL);
		assertThat(changes(String.format(request, "", a), String.format(request, "", a))).isEmpty();
	}

	@Test
	void constants() {
		String none = "{type: string}";
		String a = "{type: string, const: a}";
		assertThat(changes(request(a), request("{type: string, const: b}"))).containsExactly(SCHEMA_CONST_CHANGED);
		assertThat(changes(response(a), response("{type: string, const: b}"))).containsExactly(SCHEMA_CONST_CHANGED);
		assertThat(changes(request(none), request(a))).containsExactly(SCHEMA_CONST_ADDED);
		assertThat(changes(request(a), request(none))).containsExactly(SCHEMA_CONST_REMOVED);
		assertThat(changes(response(none), response(a))).containsExactly(RESPONSE_CONST_ADDED);
		assertThat(changes(response(a), response(none))).containsExactly(RESPONSE_CONST_REMOVED);
		assertThat(changes(request("{const: null}"), request("{const: {b: 1}}"))).containsExactly(SCHEMA_CONST_CHANGED);
	}

	@Test
	void constantAndEnumAreComparedByTheirValues() {
		String a = "{type: string, const: a}";
		assertThat(changes(request(a), request("{type: string, enum: [a]}"))).isEmpty();
		assertThat(changes(request(a), request("{type: string, enum: [a, b]}"))).containsExactly(SCHEMA_CONST_REMOVED);
		assertThat(changes(response("{type: string, enum: [a, b]}"), response(a))).containsExactly(RESPONSE_CONST_ADDED);
		assertThat(changes(request(a), request("{type: string, enum: [b, c]}"))).containsExactly(SCHEMA_CONST_CHANGED);
	}

	@Test
	void parametersWithSameNameAreMatchedByLocation() {
		String inPath = "{name: id, in: path, required: true, schema: {type: string}}";
		String inQuery = "{name: id, in: query, schema: {type: integer}}";
		String both = get("parameters: [" + inPath + ", " + inQuery + "]");
		String swapped = get("parameters: [" + inQuery + ", " + inPath + "]");
		String onlyPath = get("parameters: [" + inPath + "]");
		assertThat(changes(both, swapped)).isEmpty();
		assertThat(changes(onlyPath, swapped)).containsExactly(PARAMETER_ADDED);
		assertThat(changes(swapped, onlyPath)).containsExactly(PARAMETER_REMOVED);
	}

	@Test
	void propertiesMovedBetweenSchemaAndAllOf() {
		String flat = "{required: [id], properties: {id: {type: string, maxLength: 5}, n: {type: string}}}";
		String composed = "{properties: {n: {type: string}}, allOf: [{required: [id], properties: {id: {type: string, maxLength: %s}}}%s]}";
		String same = String.format(composed, 5, "");
		assertThat(changes(request(flat), request(same))).isEmpty();
		assertThat(changes(request(same), request(flat))).isEmpty();
		assertThat(changes(response(flat), response(same))).isEmpty();
		assertThat(changes(response(same), response(flat))).isEmpty();
		// other elements of allOf exist in both versions
		String other = "{allOf: [{title: a, properties: {n: {type: string}%s}}, {title: b, properties: {m: {type: string}%s}}]}";
		String id = ", id: {type: string}";
		assertThat(changes(response(String.format(other, id, "")), response(String.format(other, "", id)))).isEmpty();
		// the moved property itself differs
		assertThat(changes(request(flat), request(String.format(composed, 3, "")))).containsExactly(SCHEMA_MAX_LENGTH_DECREASED);
		assertThat(changes(request(String.format(composed, 5, "")), request(flat.replace("5", "3")))).containsExactly(SCHEMA_MAX_LENGTH_DECREASED);
	}

	@Test
	void movedPropertyOfRecursiveSchema() {
		String api = request("{$ref: '#/components/schemas/N'}") + "components: {schemas: {N: %s}}\n";
		String properties = "properties: {next: {$ref: '#/components/schemas/N'}, v: {type: string, maxLength: %s}}";
		String flat = String.format(api, "{" + String.format(properties, 5) + "}");
		assertThat(changes(flat, String.format(api, "{allOf: [{" + String.format(properties, 5) + "}]}"))).isEmpty();
		assertThat(changes(flat, String.format(api, "{allOf: [{" + String.format(properties, 3) + "}]}"))).containsExactly(SCHEMA_MAX_LENGTH_DECREASED);
	}

	@Test
	void newAndRemovedPropertiesWithRestrictedAccess() {
		String none = "{properties: {n: {type: string}}}";
		String property = "{required: [id], properties: {n: {type: string}, id: {type: string, %s: true}}}";
		String readOnly = String.format(property, "readOnly");
		String writeOnly = String.format(property, "writeOnly");
		assertThat(changes(request(none), request(readOnly))).containsExactly(SCHEMA_PROPERTY_ADDED);
		assertThat(changes(request(none), request(writeOnly))).containsExactlyInAnyOrder(SCHEMA_PROPERTY_ADDED, SCHEMA_PROPERTY_REQUIRED_ADDED);
		assertThat(changes(response(writeOnly), response(none))).containsExactly(SCHEMA_PROPERTY_REMOVED);
		assertThat(changes(response(readOnly), response(none))).containsExactlyInAnyOrder(RESPONSE_PROPERTY_REMOVED, RESPONSE_PROPERTY_REQUIRED_REMOVED);
		// the same within a new element of allOf
		assertThat(changes(request("{allOf: [" + none + "]}"), request("{allOf: [" + none + ", " + readOnly + "]}"))).containsExactly(SCHEMA_PROPERTY_ADDED);
	}

	@Test
	void recursiveSchemaIsRatedIfItIsAlsoUsedAtAPlaceThatIsNotRated() {
		for (String unrated : new String[]{"patternProperties: {x: %s}", "not: %s"}) {
			String reference = "{$ref: '#/components/schemas/M'}";
			String api = request("{$ref: '#/components/schemas/N'}") + "components: {schemas: {"
				+ "N: {properties: {a: {" + String.format(unrated, reference) + "}, b: " + reference + "}}, "
				+ "M: {properties: {m: {type: string, maxLength: %s}, back: {$ref: '#/components/schemas/N'}}}}}\n";
			assertThat(changes(String.format(api, 9), String.format(api, 3))).as(unrated).containsExactly(SCHEMA_MAX_LENGTH_DECREASED);
		}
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
