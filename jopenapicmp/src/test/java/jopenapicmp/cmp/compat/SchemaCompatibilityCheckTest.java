package jopenapicmp.cmp.compat;

import jopenapicmp.cmp.ApiComparator;
import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ApiCompatibilityCheck;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.model.asyncapi.AsyncApi;
import jopenapicmp.output.OutputProcessor;
import jopenapicmp.output.StdoutOutputSink;
import jopenapicmp.parser.ApiParser;
import jopenapicmp.util.AccessHelper;
import jopenapicmp.util.TestUtil;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Set;

class SchemaCompatibilityCheckTest {

	@Test
	void testSchemaPropertyAdded() {
		ApiComparator comparator = new ApiComparator();
		ApiParser parser = new ApiParser();
		AsyncApi oldApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+json;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string").getBytes(StandardCharsets.UTF_8), "/path");
		AsyncApi newApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+yaml;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string\n" +
			"                role:\n" +
			"                    type: string").getBytes(StandardCharsets.UTF_8), "/path");

		ObjectDiff objectDiff = comparator.compare(oldApi, newApi);
		ApiCompatibilityCheck apiCompatibilityCheck = new ApiCompatibilityCheck();
		apiCompatibilityCheck.check(objectDiff);

		Assertions.assertThat(objectDiff.getMapDiffs().get("channels")
			.getMapDiffEntries().get("userSignedUp")
			.getObjectDiff().getObjectDiffs().get("subscribe")
			.getObjectDiffs().get("message")
			.getObjectDiffs().get("payload")
			.getMapDiffs().get("properties")
			.getMapDiffEntries().get("role")
			.getApiCompatibilityChanges()).contains(ApiCompatibilityChange.SCHEMA_PROPERTY_ADDED);
	}

	@Test
	void testSchemaPropertyRemoved() {
		ApiComparator comparator = new ApiComparator();
		ApiParser parser = new ApiParser();
		AsyncApi oldApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+json;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string\n" +
			"                role:\n" +
			"                    type: string").getBytes(StandardCharsets.UTF_8), "/path");
		AsyncApi newApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+yaml;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string").getBytes(StandardCharsets.UTF_8), "/path");

		ObjectDiff objectDiff = comparator.compare(oldApi, newApi);
		ApiCompatibilityCheck apiCompatibilityCheck = new ApiCompatibilityCheck();
		apiCompatibilityCheck.check(objectDiff);

		Assertions.assertThat(objectDiff.getMapDiffs().get("channels")
			.getMapDiffEntries().get("userSignedUp")
			.getObjectDiff().getObjectDiffs().get("subscribe")
			.getObjectDiffs().get("message")
			.getObjectDiffs().get("payload")
			.getMapDiffs().get("properties")
			.getMapDiffEntries().get("role")
			.getApiCompatibilityChanges()).contains(ApiCompatibilityChange.SCHEMA_PROPERTY_REMOVED);
	}

	@Test
	void testSchemaPropertyRemovedRequired() {
		ApiComparator comparator = new ApiComparator();
		ApiParser parser = new ApiParser();
		AsyncApi oldApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+json;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string\n" +
			"                role:\n" +
			"                    type: string\n" +
			"            required:\n" +
			"                - user\n" +
			"                - role").getBytes(StandardCharsets.UTF_8), "/path");
		AsyncApi newApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+yaml;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string\n" +
			"            required:\n" +
			"                - user").getBytes(StandardCharsets.UTF_8), "/path");

		ObjectDiff objectDiff = comparator.compare(oldApi, newApi);
		ApiCompatibilityCheck apiCompatibilityCheck = new ApiCompatibilityCheck();
		apiCompatibilityCheck.check(objectDiff);

		Assertions.assertThat(objectDiff.getMapDiffs().get("channels")
			.getMapDiffEntries().get("userSignedUp")
			.getObjectDiff().getObjectDiffs().get("subscribe")
			.getObjectDiffs().get("message")
			.getObjectDiffs().get("payload")
			.getListDiffs().get("required")
			.getListDiffEntryByName("role")
			.getApiCompatibilityChanges()).contains(ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_REMOVED);
	}

	@Test
	void testSchemaPropertyAddedRequired() {
		ApiComparator comparator = new ApiComparator();
		ApiParser parser = new ApiParser();
		AsyncApi oldApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+json;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string\n" +
			"            required:\n" +
			"                - user").getBytes(StandardCharsets.UTF_8), "/path");
		AsyncApi newApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+yaml;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string\n" +
			"                    minLength: 6\n" +
			"                role:\n" +
			"                    type: string\n" +
			"            required:\n" +
			"                - user\n" +
			"                - role").getBytes(StandardCharsets.UTF_8), "/path");

		ObjectDiff objectDiff = comparator.compare(oldApi, newApi);
		ApiCompatibilityCheck apiCompatibilityCheck = new ApiCompatibilityCheck();
		apiCompatibilityCheck.check(objectDiff);

		Assertions.assertThat(objectDiff.getMapDiffs().get("channels")
			.getMapDiffEntries().get("userSignedUp")
			.getObjectDiff().getObjectDiffs().get("subscribe")
			.getObjectDiffs().get("message")
			.getObjectDiffs().get("payload")
			.getListDiffs().get("required")
			.getListDiffEntryByName("role")
			.getApiCompatibilityChanges()).contains(ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_ADDED);
	}

	@Test
	void testSchemaPropertyAddedDeeper() {
		ApiComparator comparator = new ApiComparator();
		ApiParser parser = new ApiParser();
		AsyncApi oldApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+json;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: object\n" +
			"                    properties:\n" +
			"                        name:\n" +
			"                            type: string\n" +
			"                        email:\n" +
			"                            type: string").getBytes(StandardCharsets.UTF_8), "/path");
		AsyncApi newApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+yaml;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: object\n" +
			"                    properties:\n" +
			"                        firstName:\n" +
			"                            type: string\n" +
			"                        lastName:\n" +
			"                            type: string\n" +
			"                        email:\n" +
			"                            type: string").getBytes(StandardCharsets.UTF_8), "/path");

		ObjectDiff objectDiff = comparator.compare(oldApi, newApi);
		ApiCompatibilityCheck apiCompatibilityCheck = new ApiCompatibilityCheck();
		apiCompatibilityCheck.check(objectDiff);

		Assertions.assertThat(AccessHelper.get(objectDiff, "channels.userSignedUp.subscribe.message.payload.properties.user.properties.name")
			.getChangeStatus()).isEqualTo(ChangeStatus.REMOVED);
		Assertions.assertThat(((HasCompatibilityChanges) AccessHelper.get(objectDiff,
			"channels.userSignedUp.subscribe.message.payload.properties.user.properties.name"))
			.getApiCompatibilityChanges()).contains(ApiCompatibilityChange.SCHEMA_PROPERTY_REMOVED);
		Assertions.assertThat(AccessHelper.get(objectDiff, "channels.userSignedUp.subscribe.message.payload.properties.user.properties.firstName")
			.getChangeStatus()).isEqualTo(ChangeStatus.ADDED);
		Assertions.assertThat(((HasCompatibilityChanges) AccessHelper.get(objectDiff,
			"channels.userSignedUp.subscribe.message.payload.properties.user.properties.firstName"))
			.getApiCompatibilityChanges()).contains(ApiCompatibilityChange.SCHEMA_PROPERTY_ADDED);
		Assertions.assertThat(AccessHelper.get(objectDiff, "channels.userSignedUp.subscribe.message.payload.properties.user.properties.lastName")
			.getChangeStatus()).isEqualTo(ChangeStatus.ADDED);
		Assertions.assertThat(((HasCompatibilityChanges) AccessHelper.get(objectDiff,
			"channels.userSignedUp.subscribe.message.payload.properties.user.properties.lastName"))
			.getApiCompatibilityChanges()).contains(ApiCompatibilityChange.SCHEMA_PROPERTY_ADDED);
		Assertions.assertThat(AccessHelper.get(objectDiff, "channels.userSignedUp.subscribe.message.payload.properties.user.properties.email")
			.getChangeStatus()).isEqualTo(ChangeStatus.UNCHANGED);
		Assertions.assertThat(((HasCompatibilityChanges) AccessHelper.get(objectDiff,
			"channels.userSignedUp.subscribe.message.payload.properties.user.properties.email"))
			.getApiCompatibilityChanges()).isEmpty();
	}

	@Test
	void testSchemaMinLengthDecreased() {
		ApiComparator comparator = new ApiComparator();
		ApiParser parser = new ApiParser();
		AsyncApi oldApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+json;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string\n" +
			"                    minLength: 10").getBytes(StandardCharsets.UTF_8), "/path");
		AsyncApi newApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        schemaFormat: application/schema+yaml;version=draft-07\n" +
			"        payload:\n" +
			"            type: object\n" +
			"            properties:\n" +
			"                user:\n" +
			"                    type: string\n" +
			"                    minLength: 5").getBytes(StandardCharsets.UTF_8), "/path");

		ObjectDiff objectDiff = comparator.compare(oldApi, newApi);
		ApiCompatibilityCheck apiCompatibilityCheck = new ApiCompatibilityCheck();
		apiCompatibilityCheck.check(objectDiff);

		Assertions.assertThat(((HasCompatibilityChanges) AccessHelper.get(objectDiff,
			"channels.userSignedUp.subscribe.message.payload.properties.user.minLength"))
			.getApiCompatibilityChanges()).contains(ApiCompatibilityChange.SCHEMA_MIN_LENGTH_DECREASED);
	}

	@Test
	void testSchemaOneOfRef() {
		ApiComparator comparator = new ApiComparator();
		ApiParser parser = new ApiParser();
		AsyncApi oldApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        oneOf:\n" +
			"          - $ref: \"#/components/messages/M1\"\n" +
			"          - $ref: \"#/components/messages/M2\"\n" +
			"components:\n" +
			"  messages:\n" +
			"    M1:\n" +
			"      title: \"Title1\"\n" +
			"    M2:\n" +
			"      title: \"Title2\"").getBytes(StandardCharsets.UTF_8), "/path");
		AsyncApi newApi = (AsyncApi) parser.parse(("asyncapi: 2.6.0\n" +
			"channels:\n" +
			"  userSignedUp:\n" +
			"    subscribe:\n" +
			"      operationId: userSignup\n" +
			"      summary: Action to sign a user up.\n" +
			"      description: A longer description\n" +
			"      message:\n" +
			"        oneOf:\n" +
			"          - $ref: \"#/components/messages/M1\"\n" +
			"          - $ref: \"#/components/messages/M2\"\n" +
			"components:\n" +
			"  messages:\n" +
			"    M1:\n" +
			"      title: \"Title1\"\n" +
			"    M2:\n" +
			"      title: \"Title2\"").getBytes(StandardCharsets.UTF_8), "/path");

		ObjectDiff objectDiff = comparator.compare(oldApi, newApi);
		ApiCompatibilityCheck apiCompatibilityCheck = new ApiCompatibilityCheck();
		apiCompatibilityCheck.check(objectDiff);

		Assertions.assertThat(AccessHelper.get(objectDiff,
			"channels.userSignedUp.subscribe.message.oneOf").getChangeStatus()
		).isEqualTo(ChangeStatus.UNCHANGED);
		Assertions.assertThat(AccessHelper.get(objectDiff,
			"channels.userSignedUp.subscribe.message.oneOf[0]").getChangeStatus()
		).isEqualTo(ChangeStatus.UNCHANGED);
		Assertions.assertThat(AccessHelper.get(objectDiff,
			"channels.userSignedUp.subscribe.message.oneOf[1]").getChangeStatus()
		).isEqualTo(ChangeStatus.UNCHANGED);
	}

	@Test
	void itemsOfMessages() {
		assertItems("{type: string}", "{type: integer}", ApiCompatibilityChange.SCHEMA_TYPE_CHANGED);
		assertItems("{type: object, properties: {a: {const: x}}}", "{type: object, properties: {a: {const: y}}}", ApiCompatibilityChange.SCHEMA_CONST_CHANGED);
		assertItems("{type: string}", "{type: string}");
		// a schema for each element
		assertItems("[{type: string}, {type: string}]", "[{type: string}, {type: integer}]", ApiCompatibilityChange.SCHEMA_TYPE_CHANGED);
		assertItems("true", "true");
	}

	@Test
	void recursiveItemsOfMessages() {
		String yaml = "asyncapi: 2.6.0\nchannels: {c: {subscribe: {message: {payload: {$ref: '#/components/schemas/Node'}}}}}\n"
			+ "components: {schemas: {Node: {type: object, properties: {v: {type: %s}, children: {type: array, items: {$ref: '#/components/schemas/Node'}}}}}}\n";
		ObjectDiff diff = new ApiCompatibilityCheck().check(TestUtil.compareAsyncApiYaml(String.format(yaml, "string"), String.format(yaml, "integer")));
		Assertions.assertThat(ApiCompatibilityCheck.findBackwardIncompatibleChanges(diff)).containsExactly(ApiCompatibilityChange.SCHEMA_TYPE_CHANGED);
	}

	@Test
	void allOfOfMessages() {
		String a = "{title: a, properties: {a: {type: string}}}";
		String b = "{title: b, properties: {b: {type: string}}, required: [b]}";
		String one = "{allOf: [" + a + "]}";
		String both = "{allOf: [" + a + ", " + b + "]}";
		Assertions.assertThat(changesOfPayload(one, both)).containsExactly(ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_ADDED);
		Assertions.assertThat(changesOfPayload("{type: object}", "{type: object, allOf: [" + b + "]}")).containsExactly(ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_ADDED);
		Assertions.assertThat(changesOfPayload(both, one)).isEmpty();
		Assertions.assertThat(changesOfPayload(both, both)).isEmpty();
		Assertions.assertThat(changesOfPayload(one, one.replace("string", "integer"))).containsExactly(ApiCompatibilityChange.SCHEMA_TYPE_CHANGED);
		// the property has already been required before
		Assertions.assertThat(changesOfPayload(both, "{allOf: [" + a + ", " + b + ", {title: c, required: [b]}]}")).isEmpty();
	}

	@Test
	void recursiveAllOfOfMessages() {
		String yaml = "asyncapi: 2.6.0\nchannels: {c: {subscribe: {message: {payload: {$ref: '#/components/schemas/Node'}}}}}\n"
			+ "components: {schemas: {Base: {properties: {next: {$ref: '#/components/schemas/Node'}, v: {type: %s}}}, Node: {allOf: [{$ref: '#/components/schemas/Base'}%s]}}}\n";
		ObjectDiff diff = new ApiCompatibilityCheck().check(TestUtil.compareAsyncApiYaml(
			String.format(yaml, "string", ""), String.format(yaml, "integer", ", {title: n, required: [v]}")));
		Assertions.assertThat(ApiCompatibilityCheck.findBackwardIncompatibleChanges(diff))
			.containsExactly(ApiCompatibilityChange.SCHEMA_TYPE_CHANGED, ApiCompatibilityChange.SCHEMA_PROPERTY_REQUIRED_ADDED);
	}

	private static Set<ApiCompatibilityChange> changesOfPayload(String oldPayload, String newPayload) {
		String yaml = "asyncapi: 2.6.0\nchannels: {c: {subscribe: {message: {payload: %s}}}}\n";
		return ApiCompatibilityCheck.findBackwardIncompatibleChanges(new ApiCompatibilityCheck().check(
			TestUtil.compareAsyncApiYaml(String.format(yaml, oldPayload), String.format(yaml, newPayload))));
	}

	private static void assertItems(String oldItems, String newItems, ApiCompatibilityChange... expected) {
		String yaml = "asyncapi: 2.6.0\nchannels: {c: {subscribe: {message: {payload: {type: array, items: %s}}}}}\n";
		ObjectDiff diff = new ApiCompatibilityCheck().check(TestUtil.compareAsyncApiYaml(String.format(yaml, oldItems), String.format(yaml, newItems)));
		Assertions.assertThat(ApiCompatibilityCheck.findBackwardIncompatibleChanges(diff)).containsExactly(expected);
		StdoutOutputSink sink = new StdoutOutputSink();
		new OutputProcessor(sink).process(diff);
		for (ApiCompatibilityChange change : expected) {
			Assertions.assertThat(sink.toString()).contains("# !***").contains("compatibility change: " + change);
		}
	}
}
