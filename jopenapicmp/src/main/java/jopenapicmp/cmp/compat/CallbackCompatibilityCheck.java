package jopenapicmp.cmp.compat;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.SchemaCompatibilityCheck.Usage;
import jopenapicmp.cmp.diff.ListDiff;
import jopenapicmp.cmp.diff.MapDiff;
import jopenapicmp.cmp.diff.ObjectDiff;

/**
 * Checks the callbacks of an operation. The roles are swapped: the client of the API receives the requests and writes the
 * responses. Headers of these responses are not rated.
 */
class CallbackCompatibilityCheck {

	static void check(ObjectDiff operationDiff) {
		MapDiff callbacksDiff = operationDiff.getMapDiffs().get("callbacks");
		if (callbacksDiff == null) {
			return;
		}
		for (MapDiff.MapDiffEntry callbackDiff : callbacksDiff.getMapDiffEntries().values()) {
			if (!rateAddedOrRemoved(callbackDiff)) {
				checkCallback(callbackDiff.getObjectDiff());
			}
		}
	}

	private static boolean rateAddedOrRemoved(MapDiff.MapDiffEntry diff) {
		if (diff.getChangeStatus() == ChangeStatus.ADDED) {
			diff.addCompatibilityChange(ApiCompatibilityChange.CALLBACK_ADDED);
			return true;
		} else if (diff.getChangeStatus() == ChangeStatus.REMOVED) {
			diff.addCompatibilityChange(ApiCompatibilityChange.CALLBACK_REMOVED);
			return true;
		}
		return false;
	}

	private static void checkCallback(ObjectDiff callbackDiff) {
		MapDiff pathItemsDiff = callbackDiff.getMapDiffs().get("pathItems");
		if (pathItemsDiff == null) {
			return;
		}
		for (MapDiff.MapDiffEntry pathItemDiff : pathItemsDiff.getMapDiffEntries().values()) {
			if (!rateAddedOrRemoved(pathItemDiff)) {
				checkPathItem(pathItemDiff.getObjectDiff());
			}
		}
	}

	private static void checkPathItem(ObjectDiff pathItemDiff) {
		checkParameters(pathItemDiff);
		for (String method : PathCompatibilityCheck.METHODS) {
			ObjectDiff operationDiff = pathItemDiff.getObjectDiffs().get(method);
			if (operationDiff == null || operationDiff.isNull()) {
				continue;
			}
			if (operationDiff.getChangeStatus() == ChangeStatus.ADDED) {
				operationDiff.addCompatibilityChange(ApiCompatibilityChange.CALLBACK_ADDED);
			} else if (operationDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				operationDiff.addCompatibilityChange(ApiCompatibilityChange.CALLBACK_REMOVED);
			} else {
				checkParameters(operationDiff);
				checkRequestBody(operationDiff);
				checkResponses(operationDiff);
			}
		}
	}

	private static void checkParameters(ObjectDiff diff) {
		ListDiff parametersDiff = diff.getListDiffs().get("parameters");
		if (parametersDiff == null) {
			return;
		}
		for (ListDiff.ListDiffEntry<?> parameterDiff : parametersDiff.getListDiffsEntries()) {
			if (parameterDiff.getChangeStatus() == ChangeStatus.ADDED) {
				parameterDiff.addCompatibilityChange(ApiCompatibilityChange.PARAMETER_ADDED);
			} else if (parameterDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				parameterDiff.addCompatibilityChange(ApiCompatibilityChange.PARAMETER_REMOVED);
			} else {
				checkReceived(parameterDiff.getObjectDiff());
				HttpOperationCompatibilityCheck.checkSchema(parameterDiff.getObjectDiff(), Usage.RESPONSE);
			}
		}
	}

	private static void checkRequestBody(ObjectDiff operationDiff) {
		ObjectDiff requestBodyDiff = operationDiff.getObjectDiffs().get("requestBody");
		if (requestBodyDiff == null) {
			return;
		}
		if (requestBodyDiff.getChangeStatus() == ChangeStatus.ADDED) {
			requestBodyDiff.addCompatibilityChange(ApiCompatibilityChange.REQUEST_BODY_ADDED);
		} else if (requestBodyDiff.getChangeStatus() == ChangeStatus.REMOVED) {
			requestBodyDiff.addCompatibilityChange(ApiCompatibilityChange.REQUEST_BODY_REMOVED);
		} else {
			checkReceived(requestBodyDiff);
			HttpOperationCompatibilityCheck.checkContent(requestBodyDiff, Usage.RESPONSE);
		}
	}

	private static void checkReceived(ObjectDiff diff) {
		HttpOperationCompatibilityCheck.checkRequired(diff, ApiCompatibilityChange.CALLBACK_DATA_BECAME_REQUIRED, ApiCompatibilityChange.CALLBACK_DATA_BECAME_OPTIONAL);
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
				HttpOperationCompatibilityCheck.checkContent(responseDiff.getObjectDiff(), Usage.REQUEST);
			}
		}
	}
}
