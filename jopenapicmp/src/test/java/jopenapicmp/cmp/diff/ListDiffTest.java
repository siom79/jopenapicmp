package jopenapicmp.cmp.diff;

import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.model.openapi.Schema;
import jopenapicmp.model.openapi.Server;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

class ListDiffTest {

	@Test
	void elementsWithoutIdAreMatchedByOrder() {
		ListDiff diff = ListDiff.compare(Arrays.asList(schema("string"), schema("integer")), Collections.singletonList(schema("string")));

		assertThat(diff.getListDiffsEntries()).extracting(e -> e.getChangeStatus())
			.containsExactly(ChangeStatus.UNCHANGED, ChangeStatus.REMOVED);
	}

	@Test
	void serversAreMatchedByUrl() {
		ListDiff diff = ListDiff.compare(Arrays.asList(server("a"), server("b")), Arrays.asList(server("c"), server("b")));

		assertThat(diff.getListDiffsEntries()).extracting(e -> e.getChangeStatus())
			.containsExactly(ChangeStatus.REMOVED, ChangeStatus.UNCHANGED, ChangeStatus.ADDED);
	}

	private static Schema schema(String type) {
		Schema schema = new Schema();
		schema.setType(type);
		return schema;
	}

	private static Server server(String url) {
		Server server = new Server();
		server.setUrl(url);
		return server;
	}
}
