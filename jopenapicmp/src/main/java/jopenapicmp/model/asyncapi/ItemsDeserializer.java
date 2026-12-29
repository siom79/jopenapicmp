package jopenapicmp.model.asyncapi;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Until JSON schema draft 2019-09 the attribute <code>items</code> is either the schema of all elements or a list with the
 * schema of each element.
 */
class ItemsDeserializer extends JsonDeserializer<ItemsDeserializer.Items> {

	@JsonDeserialize(using = ItemsDeserializer.class)
	static class Items {
		/** null if there is a list */
		private Schema schema;
		/** null if there is a single schema */
		private List<Schema> list;

		Schema getSchema() {
			return schema;
		}

		List<Schema> getList() {
			return list;
		}
	}

	@Override
	public Items deserialize(JsonParser parser, DeserializationContext context) throws IOException {
		JsonNode node = context.readTree(parser);
		Items items = new Items();
		if (node.isArray()) {
			items.list = new ArrayList<>();
			for (JsonNode element : node) {
				items.list.add(context.readTreeAsValue(element, Schema.class));
			}
		} else {
			items.schema = context.readTreeAsValue(node, Schema.class);
		}
		return items;
	}
}
