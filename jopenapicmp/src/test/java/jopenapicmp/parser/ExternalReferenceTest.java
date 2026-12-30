package jopenapicmp.parser;

import jopenapicmp.JAsyncApiCmpUserException;
import jopenapicmp.cmp.ApiComparator;
import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ApiCompatibilityCheck;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.loader.FileLoader;
import jopenapicmp.model.openapi.OpenApi;
import jopenapicmp.model.openapi.Schema;
import jopenapicmp.output.OutputProcessor;
import jopenapicmp.output.StdoutOutputSink;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExternalReferenceTest {
	@TempDir
	Path tempDir;

	@Test
	void referencesAreRelativeToTheFileThatContainsThem() throws IOException {
		write("api.yaml", api("schemas/pet.yaml"));
		write("schemas/pet.yaml", "properties: {id: {$ref: '../common/my%20types.json#/Id'}, name: {$ref: '#/definitions/Name'}, error: {$ref: '../api.yaml#/components/schemas/Error'}}"
			+ "\ndefinitions: {Name: {type: string, maxLength: 5}}");
		write("common/my types.json", "{\"Id\": {\"type\": \"integer\"}}");

		Schema schema = schemaOf(parse("api.yaml"));

		assertThat(schema.getRef()).isEqualTo("schemas/pet.yaml");
		assertThat(schema.getProperties().get("id").getType()).isEqualTo("integer");
		assertThat(schema.getProperties().get("id").getRef()).isEqualTo("common/my types.json#/Id");
		assertThat(schema.getProperties().get("name").getMaxLength()).isEqualTo(5);
		assertThat(schema.getProperties().get("error").getRef()).isEqualTo("#/components/schemas/Error");
		assertThat(schema.getProperties().get("error").getDescription()).isEqualTo("an error");
	}

	@Test
	void changesWithinOtherFilesAreRatedAndPrinted() throws IOException {
		for (String version : new String[]{"old", "new"}) {
			write(version + "/api.yaml", api("node.yaml"));
			write(version + "/value.yaml", "V: {type: " + ("old".equals(version) ? "string" : "integer") + "}");
			// the schema is recursive
			write(version + "/node.yaml", "properties: {next: {$ref: 'node.yaml'}, value: {$ref: 'value.yaml#/V'}}");
		}

		ObjectDiff diff = new ApiCompatibilityCheck().check(new ApiComparator().compare(parse("old/api.yaml"), parse("new/api.yaml")));

		assertThat(ApiCompatibilityCheck.findBackwardIncompatibleChanges(diff)).containsExactly(ApiCompatibilityChange.SCHEMA_TYPE_CHANGED);
		StdoutOutputSink sink = new StdoutOutputSink();
		new OutputProcessor(sink).process(diff);
		assertThat(sink.toString()).contains("type: integer # !*** old: string, compatibility change: SCHEMA_TYPE_CHANGED");
	}

	@Test
	void pathItemsCanBeReferences() throws IOException {
		write("api.yaml", "openapi: 3.0.0\npaths: {'/a/{id}': {$ref: 'paths.yaml#/~1a~1%7Bid%7D'}}");
		write("paths.yaml", "/a/{id}: {get: {operationId: a}}");

		assertThat(parse("api.yaml").getPaths().get("/a/{id}").getGet().getOperationId()).isEqualTo("a");
	}

	@Test
	void otherFilesCanBeLargerThanTheDefaultLimitOfSnakeYaml() throws IOException {
		write("api.yaml", api("large.yaml"));
		write("large.yaml", "#" + "x".repeat(4_000_000) + "\ntype: integer\n");

		assertThat(schemaOf(parse("api.yaml")).getType()).isEqualTo("integer");
	}

	@Test
	void unresolvableReferences() throws IOException {
		write("missing.yaml", api("x.yaml"));
		write("pointer.yaml", api("empty.yaml#/x"));
		write("empty.yaml", "{}");
		write("url.yaml", api("https://example.org/x.yaml"));

		assertThatThrownBy(() -> parse("missing.yaml")).isInstanceOf(JAsyncApiCmpUserException.class).hasMessageContaining("x.yaml");
		assertThatThrownBy(() -> parse("pointer.yaml")).hasMessageContaining("Unresolvable reference: empty.yaml#/x");
		assertThatThrownBy(() -> parse("url.yaml")).hasMessageContaining("References to URLs are not supported");
	}

	@Test
	void filesAreOnlyReadOnDemand() throws IOException {
		Path file = write("api.yaml", api("pet.yaml"));
		write("pet.yaml", "{type: object}");

		assertThatThrownBy(() -> new ApiParser().parse(Files.readAllBytes(file), file.toString()))
			.isInstanceOf(JAsyncApiCmpUserException.class).hasMessageContaining("References to other files are not supported here: pet.yaml");
	}

	private static String api(String reference) {
		return "openapi: 3.0.0\npaths: {/a: {get: {responses: {'200': {content: {a/a: {schema: {$ref: '" + reference + "'}}}}}}}}\n"
			+ "components: {schemas: {Error: {description: an error}}}\n";
	}

	private static Schema schemaOf(OpenApi api) {
		return api.getPaths().get("/a").getGet().getResponses().get("200").getContent().get("a/a").getSchema();
	}

	private Path write(String name, String content) throws IOException {
		Path file = tempDir.resolve(name);
		Files.createDirectories(file.getParent());
		return Files.writeString(file, content);
	}

	private OpenApi parse(String name) throws IOException {
		Path file = tempDir.resolve(name);
		return (OpenApi) new ApiParser(new FileLoader()).parse(Files.readAllBytes(file), file.toString());
	}
}
