package jopenapicmp.model.openapi;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jopenapicmp.model.Model;
import jopenapicmp.parser.JsonTextDeserializer;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@ToString
public class MediaType implements Model {
	private Schema schema;
	/** a single value or JSON */
	@JsonDeserialize(using = JsonTextDeserializer.class)
	private String example;
	private Map<String, Example> examples = new HashMap<>();
	private Map<String, Encoding> encoding = new HashMap<>();
}
