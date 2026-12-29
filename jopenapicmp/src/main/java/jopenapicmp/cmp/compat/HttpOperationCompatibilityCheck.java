package jopenapicmp.cmp.compat;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.SchemaCompatibilityCheck.Usage;
import jopenapicmp.cmp.diff.ListDiff;
import jopenapicmp.cmp.diff.MapDiff;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.cmp.diff.StringDiff;
import jopenapicmp.model.openapi.Parameter;
import jopenapicmp.model.openapi.RequestBody;

import java.util.Set;

/**
 * Checks an operation of an OpenAPI specification that exists in both versions.
 */
public class HttpOperationCompatibilityCheck {
	private static final Set<String> SINGLE_VALUES = Set.of("string", "integer", "number", "boolean");

	public static void check(ObjectDiff operationDiff) {
		checkParameters(operationDiff);
		checkRequestBody(operationDiff);
		checkResponses(operationDiff);
		CallbackCompatibilityCheck.check(operationDiff);
	}

	/**
	 * @param diff an operation or a path item, as both can define parameters
	 */
	static void checkParameters(ObjectDiff diff) {
		ListDiff parametersDiff = diff.getListDiffs().get("parameters");
		if (parametersDiff == null) {
			return;
		}
		for (ListDiff.ListDiffEntry<?> parameterDiff : parametersDiff.getListDiffsEntries()) {
			if (parameterDiff.getChangeStatus() == ChangeStatus.ADDED) {
				boolean required = ((Parameter) parameterDiff.getNewValue()).isRequired();
				parameterDiff.addCompatibilityChange(required ? ApiCompatibilityChange.PARAMETER_REQUIRED_ADDED : ApiCompatibilityChange.PARAMETER_ADDED);
			} else if (parameterDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				parameterDiff.addCompatibilityChange(ApiCompatibilityChange.PARAMETER_REMOVED);
			} else {
				checkRequired(parameterDiff.getObjectDiff(), ApiCompatibilityChange.PARAMETER_BECAME_REQUIRED, ApiCompatibilityChange.PARAMETER_BECAME_OPTIONAL);
				checkSchema(parameterDiff.getObjectDiff(), Usage.REQUEST);
				checkLocation(parameterDiff.getObjectDiff());
				checkSerialization(parameterDiff.getObjectDiff());
				SchemaCompatibilityCheck.checkFlag(parameterDiff.getObjectDiff(), "allowEmptyValue",
					ApiCompatibilityChange.PARAMETER_EMPTY_VALUE_ALLOWED, ApiCompatibilityChange.PARAMETER_EMPTY_VALUE_DISALLOWED);
				StringDiff nameDiff = parameterDiff.getObjectDiff().getStringDiffs().get("name");
				if (nameDiff != null && nameDiff.getChangeStatus() == ChangeStatus.CHANGED) {
					// only path parameters are matched by their position
					nameDiff.addCompatibilityChange(ApiCompatibilityChange.PATH_PARAMETER_RENAMED);
				}
			}
		}
	}

	private static void checkLocation(ObjectDiff parameterDiff) {
		StringDiff inDiff = parameterDiff.getStringDiffs().get("in");
		if (inDiff != null && inDiff.getChangeStatus() == ChangeStatus.CHANGED) {
			inDiff.addCompatibilityChange(ApiCompatibilityChange.PARAMETER_LOCATION_CHANGED);
		}
	}

	private static void checkSerialization(ObjectDiff parameterDiff) {
		Parameter oldParameter = (Parameter) parameterDiff.getOldValue();
		Parameter newParameter = (Parameter) parameterDiff.getNewValue();
		StringDiff styleDiff = parameterDiff.getStringDiffs().get("style");
		StringDiff explodeDiff = parameterDiff.getStringDiffs().get("explode");
		if (styleDiff == null || explodeDiff == null) {
			return;
		}
		if (styleDiff.getChangeStatus() != ChangeStatus.UNCHANGED && !styleOf(oldParameter).equals(styleOf(newParameter))) {
			styleDiff.addCompatibilityChange(ApiCompatibilityChange.PARAMETER_SERIALIZATION_CHANGED);
		} else if (explodeDiff.getChangeStatus() != ChangeStatus.UNCHANGED && isExploded(oldParameter) != isExploded(newParameter)
			&& !(isSingleValue(oldParameter) && isSingleValue(newParameter))) {
			explodeDiff.addCompatibilityChange(ApiCompatibilityChange.PARAMETER_SERIALIZATION_CHANGED);
		}
	}

	private static String styleOf(Parameter parameter) {
		if (parameter.getStyle() != null) {
			return parameter.getStyle();
		}
		return "path".equals(parameter.getIn()) || "header".equals(parameter.getIn()) ? "simple" : "form";
	}

	private static boolean isExploded(Parameter parameter) {
		return parameter.getExplode() == null ? "form".equals(styleOf(parameter)) : Boolean.parseBoolean(parameter.getExplode());
	}

	/** The attribute explode has no effect on a single value. */
	private static boolean isSingleValue(Parameter parameter) {
		return parameter.getSchema() != null && SINGLE_VALUES.contains(String.valueOf(parameter.getSchema().getType()));
	}

	private static void checkRequestBody(ObjectDiff operationDiff) {
		ObjectDiff requestBodyDiff = operationDiff.getObjectDiffs().get("requestBody");
		if (requestBodyDiff == null) {
			return;
		}
		if (requestBodyDiff.getChangeStatus() == ChangeStatus.ADDED) {
			boolean required = ((RequestBody) requestBodyDiff.getNewValue()).isRequired();
			requestBodyDiff.addCompatibilityChange(required ? ApiCompatibilityChange.REQUEST_BODY_REQUIRED_ADDED : ApiCompatibilityChange.REQUEST_BODY_ADDED);
		} else if (requestBodyDiff.getChangeStatus() == ChangeStatus.REMOVED) {
			requestBodyDiff.addCompatibilityChange(ApiCompatibilityChange.REQUEST_BODY_REMOVED);
		} else {
			checkRequired(requestBodyDiff, ApiCompatibilityChange.REQUEST_BODY_BECAME_REQUIRED, ApiCompatibilityChange.REQUEST_BODY_BECAME_OPTIONAL);
			checkContent(requestBodyDiff, Usage.REQUEST);
		}
	}

	private static void checkResponses(ObjectDiff operationDiff) {
		MapDiff responsesDiff = operationDiff.getMapDiffs().get("responses");
		if (responsesDiff == null) {
			return;
		}
		for (MapDiff.MapDiffEntry responseDiff : responsesDiff.getMapDiffEntries().values()) {
			if (responseDiff.getChangeStatus() == ChangeStatus.ADDED) {
				responseDiff.addCompatibilityChange(ApiCompatibilityChange.RESPONSE_ADDED);
			} else if (responseDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				responseDiff.addCompatibilityChange(ApiCompatibilityChange.RESPONSE_REMOVED);
			} else {
				checkContent(responseDiff.getObjectDiff(), Usage.RESPONSE);
				checkHeaders(responseDiff.getObjectDiff());
			}
		}
	}

	private static void checkHeaders(ObjectDiff responseDiff) {
		MapDiff headersDiff = responseDiff.getMapDiffs().get("headers");
		if (headersDiff == null) {
			return;
		}
		for (MapDiff.MapDiffEntry headerDiff : headersDiff.getMapDiffEntries().values()) {
			if (headerDiff.getChangeStatus() == ChangeStatus.ADDED) {
				headerDiff.addCompatibilityChange(ApiCompatibilityChange.RESPONSE_HEADER_ADDED);
			} else if (headerDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				headerDiff.addCompatibilityChange(ApiCompatibilityChange.RESPONSE_HEADER_REMOVED);
			} else {
				checkRequired(headerDiff.getObjectDiff(), ApiCompatibilityChange.RESPONSE_HEADER_BECAME_REQUIRED, ApiCompatibilityChange.RESPONSE_HEADER_BECAME_OPTIONAL);
				checkSchema(headerDiff.getObjectDiff(), Usage.RESPONSE);
				StringDiff explodeDiff = headerDiff.getObjectDiff().getStringDiffs().get("explode");
				if (explodeDiff != null && Boolean.parseBoolean(explodeDiff.getOldValue()) != Boolean.parseBoolean(explodeDiff.getNewValue())) {
					explodeDiff.addCompatibilityChange(ApiCompatibilityChange.RESPONSE_HEADER_SERIALIZATION_CHANGED);
				}
			}
		}
	}

	static void checkContent(ObjectDiff diff, Usage usage) {
		MapDiff contentDiff = diff.getMapDiffs().get("content");
		if (contentDiff == null) {
			return;
		}
		for (MapDiff.MapDiffEntry mediaTypeDiff : contentDiff.getMapDiffEntries().values()) {
			if (mediaTypeDiff.getChangeStatus() == ChangeStatus.ADDED) {
				mediaTypeDiff.addCompatibilityChange(ApiCompatibilityChange.MEDIA_TYPE_ADDED);
			} else if (mediaTypeDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				mediaTypeDiff.addCompatibilityChange(ApiCompatibilityChange.MEDIA_TYPE_REMOVED);
			} else {
				checkSchema(mediaTypeDiff.getObjectDiff(), usage);
			}
		}
	}

	static void checkSchema(ObjectDiff diff, Usage usage) {
		ObjectDiff schemaDiff = diff.getObjectDiffs().get("schema");
		if (schemaDiff != null) {
			SchemaCompatibilityCheck.check(schemaDiff, usage);
		}
	}

	static void checkRequired(ObjectDiff diff, ApiCompatibilityChange becameRequired, ApiCompatibilityChange becameOptional) {
		SchemaCompatibilityCheck.checkFlag(diff, "required", becameRequired, becameOptional);
	}
}
