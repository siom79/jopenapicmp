package jopenapicmp.model.openapi;

import jopenapicmp.model.Model;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@ToString
public class Discriminator implements Model {
	private String propertyName;
	private Map<String, String> mapping = new HashMap<>();
}
