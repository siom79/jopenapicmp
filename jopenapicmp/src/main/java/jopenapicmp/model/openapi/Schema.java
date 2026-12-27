package jopenapicmp.model.openapi;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jopenapicmp.model.Model;
import jopenapicmp.model.Reference;
import jopenapicmp.model.asyncapi.ListId;
import jopenapicmp.model.asyncapi.SchemaPattern;
import jopenapicmp.parser.TypeDeserializer;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@ToString
public class Schema implements Model, Reference {
	@ListId
	private String title;
	@JsonDeserialize(using = TypeDeserializer.class)
	private String type;
	private String description;
	private List<String> required = new ArrayList<>();
	private Map<String, Schema> properties = new HashMap<>();
	private Object additionalProperties;
	private Map<String, Schema> patternProperties = new HashMap<>();
	private Integer minLength;
	private Integer maxLength;
	private String format;
	private BigDecimal minimum;
	private BigDecimal maximum;
	private BigDecimal multipleOf;
	/** a number or, until OpenAPI 3.0, a boolean */
	private String exclusiveMinimum;
	/** a number or, until OpenAPI 3.0, a boolean */
	private String exclusiveMaximum;
	private String pattern;
	private SchemaPattern propertyNames;
	private Integer minProperties;
	private Integer maxProperties;
	private Schema items;
	private Integer minItems;
	private Integer maxItems;
	private boolean uniqueItems;
	@JsonProperty("enum")
	private List<String> enumeration;
	@JsonProperty("const")
	private String constant;
	private boolean readOnly;
	private boolean writeOnly;
	private List<jopenapicmp.model.asyncapi.Schema> allOf;
	private List<jopenapicmp.model.asyncapi.Schema> anyOf;
	private List<jopenapicmp.model.asyncapi.Schema> oneOf;
	private jopenapicmp.model.asyncapi.Schema not;
	@JsonProperty("$ref")
	private String ref;
}
