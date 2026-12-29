package jopenapicmp.model.openapi;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jopenapicmp.model.BooleanSchema;
import jopenapicmp.model.Model;
import jopenapicmp.model.Reference;
import jopenapicmp.model.asyncapi.ListId;
import jopenapicmp.model.asyncapi.SchemaPattern;
import jopenapicmp.parser.ConstantDeserializer;
import jopenapicmp.parser.JsonTextDeserializer;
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
public class Schema implements Model, Reference, BooleanSchema {
	/** set if the schema is just <code>true</code> or <code>false</code>, see {@link BooleanSchema} */
	@JsonIgnore
	private String booleanSchema;
	@ListId
	private String title;
	@JsonDeserialize(using = TypeDeserializer.class)
	private String type;
	private String description;
	/** a single value or JSON */
	@JsonProperty("default")
	@JsonDeserialize(using = JsonTextDeserializer.class)
	private String defaultValue;
	/** until OpenAPI 3.0, later versions have the type <code>null</code> */
	private boolean nullable;
	private boolean deprecated;
	private List<String> required = new ArrayList<>();
	private Map<String, Schema> properties = new HashMap<>();
	private Schema additionalProperties;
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
	@JsonDeserialize(using = ConstantDeserializer.class)
	private String constant;
	private boolean readOnly;
	private boolean writeOnly;
	private List<Schema> allOf;
	private List<Schema> anyOf;
	private List<Schema> oneOf;
	private Schema not;
	private Discriminator discriminator;
	@JsonProperty("$ref")
	private String ref;
	/** see {@link Reference#getTarget()} */
	@JsonIgnore
	@ToString.Exclude
	private transient Schema target;

	public Schema() {
	}

	@JsonCreator(mode = JsonCreator.Mode.DELEGATING)
	Schema(boolean booleanSchema) {
		this.booleanSchema = String.valueOf(booleanSchema);
	}
}
