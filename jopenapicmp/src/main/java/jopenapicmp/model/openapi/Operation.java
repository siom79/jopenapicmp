package jopenapicmp.model.openapi;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jopenapicmp.model.Model;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@ToString
public class Operation implements Model {
	private List<String> tags = new ArrayList<>();
	private String summary;
	private String description;
	private ExternalDocumentation externalDocs;
	private String operationId;
	private List<Parameter> parameters = new ArrayList<>();
	private RequestBody requestBody;
	private Map<String, Response> responses = new HashMap<>();
	private Map<String, Callback> callbacks = new HashMap<>();
	private boolean deprecated;
	/** The alternative security requirements, each formatted like <code>scheme: [scope1, scope2]</code>. */
	@JsonDeserialize(contentUsing = SecurityRequirementDeserializer.class)
	private List<String> security = new ArrayList<>();
	private List<Server> servers = new ArrayList<>();
	/** false if the security requirements of the whole specification apply, an empty list turns them off */
	@JsonIgnore
	private transient boolean securityDeclared;

	public void setSecurity(List<String> security) {
		this.security = security;
		this.securityDeclared = security != null;
	}
}
