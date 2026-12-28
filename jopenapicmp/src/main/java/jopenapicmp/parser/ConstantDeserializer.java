package jopenapicmp.parser;

import com.fasterxml.jackson.databind.DeserializationContext;

/**
 * Like {@link JsonTextDeserializer}, but <code>null</code> is a value and differs from a missing attribute.
 */
public class ConstantDeserializer extends JsonTextDeserializer {

	@Override
	public String getNullValue(DeserializationContext context) {
		return "null";
	}
}
