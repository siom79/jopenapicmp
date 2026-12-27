package jopenapicmp.model.openapi;

import jopenapicmp.model.Model;
import jopenapicmp.model.asyncapi.ListId;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@ToString
public class Server implements Model {
	@ListId
	private String url;
	private String description;
	private Map<String, ServerVariable> variables = new HashMap<>();
}
