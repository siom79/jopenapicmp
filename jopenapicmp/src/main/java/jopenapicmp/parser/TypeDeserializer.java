package jopenapicmp.parser;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.TreeSet;

/**
 * The type of a schema is either a single type or a list of types. A list is converted to a text like
 * <code>[null, string]</code> that is independent of the order of the types, as their order has no meaning.
 */
public class TypeDeserializer extends JsonDeserializer<String> {

	@Override
	public String deserialize(JsonParser parser, DeserializationContext context) throws IOException {
		JsonNode type = context.readTree(parser);
		if (!type.isArray()) {
			return type.asText();
		}
		TreeSet<String> types = new TreeSet<>();
		type.forEach(t -> types.add(t.asText()));
		return types.size() == 1 ? types.first() : types.toString();
	}
}
