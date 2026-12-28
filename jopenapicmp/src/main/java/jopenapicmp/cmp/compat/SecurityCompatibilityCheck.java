package jopenapicmp.cmp.compat;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.diff.ListDiff;
import jopenapicmp.cmp.diff.MapDiff;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.cmp.diff.StringDiff;
import jopenapicmp.model.openapi.OpenApi;
import jopenapicmp.model.openapi.Operation;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Checks the security requirements of the operations of an OpenAPI specification. The requirements are alternatives. An
 * operation without own requirements inherits those of the whole specification.
 */
class SecurityCompatibilityCheck {
	private static final Pattern SCHEME = Pattern.compile("([^\\s{},:\\[\\]]+): \\[([^\\]]*)]");
	private final ObjectDiff apiDiff;
	/** the names of the schemes that are required by an operation in both versions */
	private final Set<String> usedSchemes = new HashSet<>();
	private boolean inheritedChecked;

	SecurityCompatibilityCheck(ObjectDiff apiDiff) {
		this.apiDiff = apiDiff;
	}

	/** @param operationDiff an operation that exists in both versions */
	void check(ObjectDiff operationDiff) {
		Operation oldOperation = (Operation) operationDiff.getOldValue();
		Operation newOperation = (Operation) operationDiff.getNewValue();
		if (oldOperation.isSecurityDeclared() || newOperation.isSecurityDeclared()) {
			rate(operationDiff.getListDiffs().get("security"),
				oldOperation.isSecurityDeclared() ? oldOperation.getSecurity() : securityOf(apiDiff.getOldValue()),
				newOperation.isSecurityDeclared() ? newOperation.getSecurity() : securityOf(apiDiff.getNewValue()));
		} else if (!inheritedChecked) {
			// the change is reported once at the place where it has been made
			inheritedChecked = true;
			rate(apiDiff.getListDiffs().get("security"), securityOf(apiDiff.getOldValue()), securityOf(apiDiff.getNewValue()));
		}
	}

	/** Checks the definitions of the schemes that are used by the operations passed to {@link #check(ObjectDiff)}. */
	void checkUsedSchemes() {
		ObjectDiff componentsDiff = apiDiff.getObjectDiffs().get("components");
		MapDiff schemesDiff = componentsDiff == null ? null : componentsDiff.getMapDiffs().get("securitySchemes");
		if (schemesDiff == null) {
			return;
		}
		schemesDiff.getMapDiffEntries().forEach((name, schemeDiff) -> {
			if (usedSchemes.contains(name) && schemeDiff.getChangeStatus() == ChangeStatus.UNCHANGED) {
				checkScheme(schemeDiff.getObjectDiff());
			}
		});
	}

	private static void checkScheme(ObjectDiff schemeDiff) {
		StringDiff typeDiff = schemeDiff.getStringDiffs().get("type");
		if (typeDiff.getChangeStatus() != ChangeStatus.UNCHANGED) {
			// the other attributes depend on the type
			typeDiff.addCompatibilityChange(ApiCompatibilityChange.SECURITY_SCHEME_CHANGED);
			return;
		}
		for (String attribute : Arrays.asList("name", "in", "scheme", "bearerFormat", "openIdConnectUrl")) {
			checkAttribute(schemeDiff, attribute);
		}
		ObjectDiff flowsDiff = schemeDiff.getObjectDiffs().get("flows");
		if (flowsDiff == null) {
			return;
		}
		for (ObjectDiff flowDiff : flowsDiff.getObjectDiffs().values()) {
			if (flowDiff.getChangeStatus() == ChangeStatus.ADDED) {
				flowDiff.addCompatibilityChange(ApiCompatibilityChange.SECURITY_FLOW_ADDED);
			} else if (flowDiff.getChangeStatus() == ChangeStatus.REMOVED) {
				flowDiff.addCompatibilityChange(ApiCompatibilityChange.SECURITY_FLOW_REMOVED);
			} else {
				for (String attribute : Arrays.asList("authorizationUrl", "tokenUrl", "refreshUrl")) {
					checkAttribute(flowDiff, attribute);
				}
			}
		}
	}

	/** An attribute that has been missing is additional information. The names of the HTTP schemes are not case-sensitive. */
	private static void checkAttribute(ObjectDiff diff, String name) {
		StringDiff stringDiff = diff.getStringDiffs().get(name);
		if (stringDiff != null && stringDiff.getOldValue() != null
			&& !("scheme".equals(name) ? stringDiff.getOldValue().equalsIgnoreCase(stringDiff.getNewValue()) : stringDiff.getOldValue().equals(stringDiff.getNewValue()))) {
			stringDiff.addCompatibilityChange(ApiCompatibilityChange.SECURITY_SCHEME_CHANGED);
		}
	}

	private static List<String> securityOf(Object api) {
		return ((OpenApi) api).getSecurity();
	}

	private void rate(ListDiff securityDiff, List<String> oldSecurity, List<String> newSecurity) {
		List<Map<String, Set<String>>> oldAlternatives = parse(oldSecurity);
		List<Map<String, Set<String>>> newAlternatives = parse(newSecurity);
		Set<String> newSchemes = newAlternatives.stream().flatMap(a -> a.keySet().stream()).collect(Collectors.toSet());
		oldAlternatives.stream().flatMap(a -> a.keySet().stream()).filter(newSchemes::contains).forEach(usedSchemes::add);
		boolean backwardCompatible = isAccepted(oldAlternatives, newAlternatives);
		boolean forwardCompatible = isAccepted(newAlternatives, oldAlternatives);
		if (!backwardCompatible && !forwardCompatible) {
			securityDiff.addCompatibilityChange(ApiCompatibilityChange.SECURITY_CHANGED);
		} else if (!backwardCompatible) {
			securityDiff.addCompatibilityChange(ApiCompatibilityChange.SECURITY_RESTRICTED);
		} else if (!forwardCompatible) {
			securityDiff.addCompatibilityChange(ApiCompatibilityChange.SECURITY_RELAXED);
		}
	}

	/** Returns whether a client is still authorized, no matter which of the alternatives it uses. */
	private static boolean isAccepted(List<Map<String, Set<String>>> used, List<Map<String, Set<String>>> required) {
		return used.stream().allMatch(credentials -> required.stream().anyMatch(requirement -> isSatisfied(requirement, credentials)));
	}

	private static boolean isSatisfied(Map<String, Set<String>> requirement, Map<String, Set<String>> credentials) {
		return requirement.entrySet().stream().allMatch(scheme ->
			credentials.containsKey(scheme.getKey()) && credentials.get(scheme.getKey()).containsAll(scheme.getValue()));
	}

	/** Converts the texts created by the parser to the scopes of each scheme. No requirement at all is the same as an empty one. */
	private static List<Map<String, Set<String>>> parse(List<String> security) {
		if (security == null || security.isEmpty()) {
			return Collections.singletonList(Collections.emptyMap());
		}
		return security.stream().map(SecurityCompatibilityCheck::parse).collect(Collectors.toList());
	}

	private static Map<String, Set<String>> parse(String requirement) {
		Map<String, Set<String>> scopesByScheme = new HashMap<>();
		Matcher matcher = SCHEME.matcher(requirement);
		while (matcher.find()) {
			String scopes = matcher.group(2);
			scopesByScheme.put(matcher.group(1), scopes.isEmpty() ? Collections.emptySet() : new HashSet<>(Arrays.asList(scopes.split(", "))));
		}
		return scopesByScheme;
	}
}
