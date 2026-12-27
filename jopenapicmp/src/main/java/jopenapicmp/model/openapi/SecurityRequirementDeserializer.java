package jopenapicmp.model.openapi;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Converts a security requirement to a text that is independent of the order of the schemes and scopes,
 * as their order has no meaning.
 */
class SecurityRequirementDeserializer extends JsonDeserializer<String> {

	@Override
	public String deserialize(JsonParser parser, DeserializationContext context) throws IOException {
		JsonNode requirement = context.readTree(parser);
		Map<String, String> schemes = new TreeMap<>();
		requirement.fields().forEachRemaining(scheme -> {
			TreeSet<String> scopes = new TreeSet<>();
			scheme.getValue().forEach(scope -> scopes.add(scope.asText()));
			schemes.put(scheme.getKey(), scopes.toString());
		});
		if (schemes.isEmpty()) {
			return "{}";
		}
		StringJoiner joiner = schemes.size() == 1 ? new StringJoiner("") : new StringJoiner(", ", "{", "}");
		schemes.forEach((scheme, scopes) -> joiner.add(scheme + ": " + scopes));
		return joiner.toString();
	}
}
