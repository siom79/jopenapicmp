package jopenapicmp.cmp.compat;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.diff.MapDiff;
import jopenapicmp.cmp.diff.ObjectDiff;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Checks the paths of an OpenAPI specification.
 */
public class PathCompatibilityCheck {

	/** The names of the HTTP methods a path item can define operations for. */
	public static final List<String> METHODS = Collections.unmodifiableList(
		Arrays.asList("get", "put", "post", "delete", "options", "head", "patch", "trace"));

	public static void check(ObjectDiff objectDiff) {
		MapDiff mapDiff = objectDiff.getMapDiffs().get("paths");
		if (mapDiff == null) {
			return;
		}
		SecurityCompatibilityCheck securityCheck = new SecurityCompatibilityCheck(objectDiff);
		for (MapDiff.MapDiffEntry pathDiff : mapDiff.getMapDiffEntries().values()) {
			if (pathDiff.getChangeStatus() == ChangeStatus.ADDED) {
				pathDiff.addCompatibilityChange(ApiCompatibilityChange.PATH_ADDED);
			} else if (pathDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				pathDiff.addCompatibilityChange(ApiCompatibilityChange.PATH_REMOVED);
			} else {
				checkPathItem(pathDiff.getObjectDiff(), securityCheck);
			}
		}
		securityCheck.checkUsedSchemes();
	}

	private static void checkPathItem(ObjectDiff pathItemDiff, SecurityCompatibilityCheck securityCheck) {
		HttpOperationCompatibilityCheck.checkParameters(pathItemDiff);
		for (String method : METHODS) {
			ObjectDiff operationDiff = pathItemDiff.getObjectDiffs().get(method);
			if (operationDiff == null || operationDiff.isNull()) {
				continue;
			}
			if (operationDiff.getChangeStatus() == ChangeStatus.ADDED) {
				operationDiff.addCompatibilityChange(ApiCompatibilityChange.OPERATION_ADDED);
			} else if (operationDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				operationDiff.addCompatibilityChange(ApiCompatibilityChange.OPERATION_REMOVED);
			} else {
				HttpOperationCompatibilityCheck.check(operationDiff);
				securityCheck.check(operationDiff);
			}
		}
	}
}
