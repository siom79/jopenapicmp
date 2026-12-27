package jopenapicmp.parser;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;

/**
 * Converts an arbitrary value to a text: a single value as it is, objects and lists as JSON.
 */
public class JsonTextDeserializer extends JsonDeserializer<String> {

	@Override
	public String deserialize(JsonParser parser, DeserializationContext context) throws IOException {
		JsonNode value = context.readTree(parser);
		return value.isValueNode() ? value.asText() : value.toString();
	}
}
