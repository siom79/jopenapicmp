package jopenapicmp.parser;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.deser.std.StdScalarDeserializer;

import java.io.IOException;
import java.math.BigDecimal;

/**
 * Reads lengths and numbers of elements. Values that exceed the range of an integer are practically unlimited
 * and are replaced by the largest integer.
 */
class CountDeserializer extends StdScalarDeserializer<Integer> {
	private static final BigDecimal MAX = BigDecimal.valueOf(Integer.MAX_VALUE);

	CountDeserializer() {
		super(Integer.class);
	}

	@Override
	public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
		if (parser.currentToken().isNumeric() && parser.getDecimalValue().compareTo(MAX) > 0) {
			return Integer.MAX_VALUE;
		}
		return _parseInteger(parser, context, Integer.class);
	}
}
