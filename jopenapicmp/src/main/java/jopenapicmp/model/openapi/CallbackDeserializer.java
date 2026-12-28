package jopenapicmp.model.openapi;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;

/**
 * The names of the attributes of a callback are expressions, apart from extensions and the reference.
 */
class CallbackDeserializer extends JsonDeserializer<Callback> {

	@Override
	public Callback deserialize(JsonParser parser, DeserializationContext context) throws IOException {
		Callback callback = new Callback();
		Iterator<Map.Entry<String, JsonNode>> fields = context.readTree(parser).fields();
		while (fields.hasNext()) {
			Map.Entry<String, JsonNode> field = fields.next();
			if ("$ref".equals(field.getKey())) {
				callback.setRef(field.getValue().asText());
			} else if (!field.getKey().startsWith("x-")) {
				callback.getPathItems().put(field.getKey(), context.readTreeAsValue(field.getValue(), PathItem.class));
			}
		}
		return callback;
	}
}
