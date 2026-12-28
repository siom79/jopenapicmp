package jopenapicmp.output;

import jopenapicmp.cmp.ApiCompatibilityCheck;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.util.TestUtil;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

public class OpenApiStdoutYamlOutputTest {

	@Test
	public void newOperation() {
		StdoutOutputSink stdoutOutputTracker = new StdoutOutputSink();
		OutputProcessor outputProcessor = new OutputProcessor(stdoutOutputTracker);
		ObjectDiff objectDiff = TestUtil.compareOpenApiYaml(
			"openapi: 3.1.0\n" +
			"info:\n" +
			"  title: \"Test\"\n" +
			"  version: \"1.0.0\"\n" +
			"paths:\n" +
			"  /pets:\n" +
			"      get:\n" +
			"        operationId: getPets\n" +
			" ",
			"openapi: 3.1.0\n" +
				"info:\n" +
				"  title: \"Test\"\n" +
				"  version: \"1.0.0\"\n" +
				"paths:\n" +
				"  /pets:\n" +
				"      get:\n" +
				"        operationId: getPets\n" +
				"      post:\n" +
				"        operationId: postPets\n"
		);

		outputProcessor.process(objectDiff);
		String output = stdoutOutputTracker.toString();

		Assertions.assertThat(output).isEqualTo("openapi: 3.1.0 # ===\n" +
			"info: # ===\n" +
			"  title: Test # ===\n" +
			"  version: 1.0.0 # ===\n" +
			"paths: # ===\n" +
			"  /pets: # ===\n" +
			"    post: # +++\n" +
			"      operationId: postPets # +++\n" +
			"    get: # ===\n" +
			"      operationId: getPets # ===\n");
	}

	@Test
	public void removedOperation() {
		StdoutOutputSink stdoutOutputTracker = new StdoutOutputSink();
		OutputProcessor outputProcessor = new OutputProcessor(stdoutOutputTracker);
		ObjectDiff objectDiff = TestUtil.compareOpenApiYaml(
			"openapi: 3.1.0\n" +
				"info:\n" +
				"  title: \"Test\"\n" +
				"  version: \"1.0.0\"\n" +
				"paths:\n" +
				"  /pets:\n" +
				"      get:\n" +
				"        operationId: getPets\n" +
				"      post:\n" +
				"        operationId: postPets\n",
			"openapi: 3.1.0\n" +
				"info:\n" +
				"  title: \"Test\"\n" +
				"  version: \"1.0.0\"\n" +
				"paths:\n" +
				"  /pets:\n" +
				"      get:\n" +
				"        operationId: getPets\n" +
				" "
		);

		outputProcessor.process(objectDiff);
		String output = stdoutOutputTracker.toString();

		Assertions.assertThat(output).isEqualTo("openapi: 3.1.0 # ===\n" +
			"info: # ===\n" +
			"  title: Test # ===\n" +
			"  version: 1.0.0 # ===\n" +
			"paths: # ===\n" +
			"  /pets: # ===\n" +
			"    post: # ---\n" +
			"      operationId: postPets # ---\n" +
			"    get: # ===\n" +
			"      operationId: getPets # ===\n");
	}

	@Test
	public void newPath() {
		StdoutOutputSink stdoutOutputTracker = new StdoutOutputSink();
		OutputProcessor outputProcessor = new OutputProcessor(stdoutOutputTracker);
		ObjectDiff objectDiff = TestUtil.compareOpenApiYaml(
			"openapi: 3.1.0\n" +
				"info:\n" +
				"  title: \"Test\"\n" +
				"  version: \"1.0.0\"\n" +
				"paths:\n" +
				"  /pets:\n" +
				"    get:\n" +
				"      operationId: getPets\n",
			"openapi: 3.1.0\n" +
				"info:\n" +
				"  title: \"Test\"\n" +
				"  version: \"1.0.0\"\n" +
				"paths:\n" +
				"  /pets:\n" +
				"    get:\n" +
				"      operationId: getPets\n" +
				"  /food:\n" +
				"    get:\n" +
				"      operationId: postPets\n"
		);

		outputProcessor.process(objectDiff);
		String output = stdoutOutputTracker.toString();

		Assertions.assertThat(output).isEqualTo("openapi: 3.1.0 # ===\n" +
			"info: # ===\n" +
			"  title: Test # ===\n" +
			"  version: 1.0.0 # ===\n" +
			"paths: # ===\n" +
			"  /pets: # ===\n" +
			"    get: # ===\n" +
			"      operationId: getPets # ===\n" +
			"  /food: # +++\n" +
			"    get: # +++\n" +
			"      operationId: postPets # +++\n");
	}

	@Test
	public void removedPath() {
		StdoutOutputSink stdoutOutputTracker = new StdoutOutputSink();
		OutputProcessor outputProcessor = new OutputProcessor(stdoutOutputTracker);
		ObjectDiff objectDiff = TestUtil.compareOpenApiYaml(
			"openapi: 3.1.0\n" +
				"info:\n" +
				"  title: \"Test\"\n" +
				"  version: \"1.0.0\"\n" +
				"paths:\n" +
				"  /pets:\n" +
				"    get:\n" +
				"      operationId: getPets\n" +
				"  /food:\n" +
				"    get:\n" +
				"      operationId: postPets\n",
			"openapi: 3.1.0\n" +
				"info:\n" +
				"  title: \"Test\"\n" +
				"  version: \"1.0.0\"\n" +
				"paths:\n" +
				"  /pets:\n" +
				"    get:\n" +
				"      operationId: getPets\n"
		);

		outputProcessor.process(objectDiff);
		String output = stdoutOutputTracker.toString();

		Assertions.assertThat(output).isEqualTo("openapi: 3.1.0 # ===\n" +
			"info: # ===\n" +
			"  title: Test # ===\n" +
			"  version: 1.0.0 # ===\n" +
			"paths: # ===\n" +
			"  /pets: # ===\n" +
			"    get: # ===\n" +
			"      operationId: getPets # ===\n" +
			"  /food: # ---\n" +
			"    get: # ---\n" +
			"      operationId: postPets # ---\n");
	}

	@Test
	public void additionalPropertiesAndCallbacks() {
		String yaml = "openapi: 3.0.0\npaths: {/a: {post: {callbacks: {c: {'{$url}': {post: {requestBody: {content: {a/a: {schema: {type: object%s}}}}}}}}}}}\n";
		Assertions.assertThat(ratedOutput(String.format(yaml, ""), String.format(yaml, ", additionalProperties: false"))).contains(
			"        c: # ===\n" +
			"          {$url}: # ===\n" +
			"            post: # ===\n",
			"additionalProperties: false # !+++, compatibility change: RESPONSE_ADDITIONAL_PROPERTIES_RESTRICTED\n");
		Assertions.assertThat(ratedOutput(String.format(yaml, ", additionalProperties: true"), String.format(yaml, ", additionalProperties: false")))
			.contains("additionalProperties: false # !***");
		Assertions.assertThat(ratedOutput(String.format(yaml, ", additionalProperties: false"), String.format(yaml, ", additionalProperties: {type: string}")))
			.contains("additionalProperties: # ===, compatibility change: RESPONSE_ADDITIONAL_PROPERTIES_ALLOWED\n", "type: string # +++");
	}

	@Test
	public void ratedElementsOfLists() {
		String yaml = "openapi: 3.0.0\npaths: {/a: {get: {parameters: [%s]}}}\n";
		Assertions.assertThat(ratedOutput(String.format(yaml, "{name: q, in: query}"), String.format(yaml, ""))).contains(
			"        - # !---, compatibility change: PARAMETER_REMOVED\n" +
			"          name: q # ---\n" +
			"          in: query # ---\n");
		Assertions.assertThat(ratedOutput(String.format(yaml, "{name: q, in: query, schema: {type: string}}"),
			String.format(yaml, "{name: q, in: query, explode: false, schema: {type: string, enum: [A], default: A, deprecated: true}}")))
			.contains("explode: false # +++", "defaultValue: A # +++", "deprecated: true # *** old: false")
			.contains("            enumeration: # !+++, compatibility change: SCHEMA_ENUM_ADDED\n              - A # +++\n");
	}

	private static String ratedOutput(String oldYaml, String newYaml) {
		StdoutOutputSink sink = new StdoutOutputSink();
		new OutputProcessor(sink).process(new ApiCompatibilityCheck().check(TestUtil.compareOpenApiYaml(oldYaml, newYaml)));
		return sink.toString();
	}

	@Test
	public void testOldVsNew() throws IOException {
		StdoutOutputSink stdoutOutputTracker = new StdoutOutputSink();
		OutputProcessor outputProcessor = new OutputProcessor(stdoutOutputTracker);
		ObjectDiff objectDiff = TestUtil.compareOpenApiYaml(
				Files.readString(Paths.get(System.getProperty("user.dir"), "src", "test", "resources", "openapi_new.yaml")),
				Files.readString(Paths.get(System.getProperty("user.dir"), "src", "test", "resources", "openapi_old.yaml"))
		);

		outputProcessor.process(objectDiff);
		String output = stdoutOutputTracker.toString();

		Assertions.assertThat(output).doesNotContain("MediaType(").doesNotContain("Schema("); // do not output toString() on Model classes
		Assertions.assertThat(output).contains("maximum: 600 # *** old: 700"); // changes on integer values
	}
}
