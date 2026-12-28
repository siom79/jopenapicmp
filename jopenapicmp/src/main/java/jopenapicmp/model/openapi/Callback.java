package jopenapicmp.model.openapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jopenapicmp.model.Model;
import jopenapicmp.model.Reference;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@ToString
@JsonDeserialize(using = CallbackDeserializer.class)
public class Callback implements Model, Reference {
	@JsonProperty("$ref")
	private String ref;
	/** the requests by the expressions their URLs are determined with, in the specification these are the attributes of the callback */
	private Map<String, PathItem> pathItems = new HashMap<>();
}
