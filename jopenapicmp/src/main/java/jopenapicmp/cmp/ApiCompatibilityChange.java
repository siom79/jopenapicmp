package jopenapicmp.cmp;

/**
 * BACKWARD compatibility means that consumers using the new schema can read data produced with the last schema.
 * FORWARD compatibility means that data produced with a new schema can be read by consumers using the last schema,
 * even though they may not be able to use the full capabilities of the new schema.
 * FULL compatibility means schemas are both backward and forward compatible.
 * For OpenAPI specifications BACKWARD compatibility means that existing clients keep working with the new version of
 * the API, FORWARD compatibility means that clients of the new version also work with the last version. As the client
 * writes requests but reads responses, the RESPONSE_* changes are rated the other way round than their SCHEMA_* counterparts.
 * (see also <a href="https://docs.confluent.io/platform/current/schema-registry/fundamentals/schema-evolution.html">here</a>)
 */
public enum ApiCompatibilityChange {
	CHANNEL_ADDED(true, true),
	CHANNEL_REMOVED(false, false),
	OPERATION_OPERATION_ID_CHANGED(false, false),
	MESSAGE_MESSAGE_ID_CHANGED(false, false),
	MESSAGE_CONTENT_TYPE_CHANGED(false, false),
	MESSAGE_SCHEMA_FORMAT_CHANGED(false, false),
	SCHEMA_TYPE_CHANGED(false, false),
	SCHEMA_PROPERTY_ADDED(true, true),
	SCHEMA_PROPERTY_REMOVED(true, true),
	SCHEMA_PROPERTY_REQUIRED_ADDED(false, true),
	SCHEMA_PROPERTY_REQUIRED_REMOVED(true, false),
	SCHEMA_MIN_LENGTH_INCREASED(false, true),
	SCHEMA_MIN_LENGTH_DECREASED(true, false),
	SCHEMA_MAX_LENGTH_INCREASED(true, false),
	SCHEMA_MAX_LENGTH_DECREASED(false, true),
	PATH_ADDED(true, true),
	PATH_REMOVED(false, false),
	OPERATION_ADDED(true, true),
	OPERATION_REMOVED(false, false),
	PARAMETER_ADDED(true, true),
	PARAMETER_REQUIRED_ADDED(false, true),
	PARAMETER_REMOVED(false, false),
	PARAMETER_BECAME_REQUIRED(false, true),
	PARAMETER_BECAME_OPTIONAL(true, false),
	REQUEST_BODY_ADDED(true, true),
	REQUEST_BODY_REQUIRED_ADDED(false, true),
	REQUEST_BODY_REMOVED(false, false),
	REQUEST_BODY_BECAME_REQUIRED(false, true),
	REQUEST_BODY_BECAME_OPTIONAL(true, false),
	RESPONSE_ADDED(true, true),
	RESPONSE_REMOVED(false, false),
	MEDIA_TYPE_ADDED(true, true),
	MEDIA_TYPE_REMOVED(false, true),
	RESPONSE_PROPERTY_REMOVED(false, true),
	RESPONSE_PROPERTY_REQUIRED_ADDED(true, false),
	RESPONSE_PROPERTY_REQUIRED_REMOVED(false, true),
	RESPONSE_MIN_LENGTH_INCREASED(true, false),
	RESPONSE_MIN_LENGTH_DECREASED(false, true),
	RESPONSE_MAX_LENGTH_INCREASED(false, true),
	RESPONSE_MAX_LENGTH_DECREASED(true, false),
	SCHEMA_MINIMUM_INCREASED(false, true),
	SCHEMA_MINIMUM_DECREASED(true, false),
	SCHEMA_MAXIMUM_INCREASED(true, false),
	SCHEMA_MAXIMUM_DECREASED(false, true),
	SCHEMA_ENUM_VALUE_ADDED(true, false),
	SCHEMA_ENUM_VALUE_REMOVED(false, true),
	RESPONSE_MINIMUM_INCREASED(true, false),
	RESPONSE_MINIMUM_DECREASED(false, true),
	RESPONSE_MAXIMUM_INCREASED(false, true),
	RESPONSE_MAXIMUM_DECREASED(true, false),
	RESPONSE_ENUM_VALUE_ADDED(false, true),
	RESPONSE_ENUM_VALUE_REMOVED(true, false),
	SCHEMA_TYPE_EXTENDED(true, false),
	SCHEMA_TYPE_RESTRICTED(false, true),
	RESPONSE_TYPE_EXTENDED(false, true),
	RESPONSE_TYPE_RESTRICTED(true, false),
	SCHEMA_ENUM_ADDED(false, true),
	SCHEMA_ENUM_REMOVED(true, false),
	RESPONSE_ENUM_ADDED(true, false),
	RESPONSE_ENUM_REMOVED(false, true),
	SCHEMA_PATTERN_CHANGED(false, false),
	SCHEMA_PATTERN_ADDED(false, true),
	SCHEMA_PATTERN_REMOVED(true, false),
	RESPONSE_PATTERN_ADDED(true, false),
	RESPONSE_PATTERN_REMOVED(false, true),
	SCHEMA_FORMAT_CHANGED(false, false),
	SCHEMA_FORMAT_EXTENDED(true, false),
	SCHEMA_FORMAT_RESTRICTED(false, true),
	RESPONSE_FORMAT_EXTENDED(false, true),
	RESPONSE_FORMAT_RESTRICTED(true, false),
	SCHEMA_MIN_ITEMS_INCREASED(false, true),
	SCHEMA_MIN_ITEMS_DECREASED(true, false),
	SCHEMA_MAX_ITEMS_INCREASED(true, false),
	SCHEMA_MAX_ITEMS_DECREASED(false, true),
	RESPONSE_MIN_ITEMS_INCREASED(true, false),
	RESPONSE_MIN_ITEMS_DECREASED(false, true),
	RESPONSE_MAX_ITEMS_INCREASED(false, true),
	RESPONSE_MAX_ITEMS_DECREASED(true, false),
	/** oneOf or anyOf as a whole has been added or removed */
	SCHEMA_ALTERNATIVES_CHANGED(false, false),
	SCHEMA_ALTERNATIVE_ADDED(true, false),
	SCHEMA_ALTERNATIVE_REMOVED(false, true),
	RESPONSE_ALTERNATIVE_ADDED(false, true),
	RESPONSE_ALTERNATIVE_REMOVED(true, false),
	RESPONSE_HEADER_ADDED(true, true),
	RESPONSE_HEADER_REMOVED(false, true),
	RESPONSE_HEADER_BECAME_REQUIRED(true, false),
	RESPONSE_HEADER_BECAME_OPTIONAL(false, true),
	SECURITY_CHANGED(false, false),
	SECURITY_RESTRICTED(false, true),
	SECURITY_RELAXED(true, false),
	PATH_PARAMETER_RENAMED(true, true);

	private final boolean backwardCompatible;
	private final boolean forwardCompatible;

	ApiCompatibilityChange(boolean backwardCompatible, boolean forwardCompatible) {
		this.backwardCompatible = backwardCompatible;
		this.forwardCompatible = forwardCompatible;
	}

	public boolean isBackwardCompatible() {
		return backwardCompatible;
	}

	public boolean isForwardCompatible() {
		return forwardCompatible;
	}
}
