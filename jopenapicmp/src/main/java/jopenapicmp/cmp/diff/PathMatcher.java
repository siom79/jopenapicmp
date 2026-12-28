package jopenapicmp.cmp.diff;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The names of path parameters are not part of the requests, hence <code>/users/{id}</code> and
 * <code>/users/{userId}</code> are the same path.
 */
final class PathMatcher {
	private static final Pattern PARAMETER = Pattern.compile("\\{([^/{}]+)}");

	private PathMatcher() {
	}

	/** Returns the new names of the paths that differ only in the names of their parameters by their old names. */
	static Map<String, String> findRenamedPaths(Set<String> oldPaths, Set<String> newPaths) {
		Map<String, List<String>> oldByTemplate = groupUnmatched(oldPaths, newPaths);
		Map<String, List<String>> newByTemplate = groupUnmatched(newPaths, oldPaths);
		Map<String, String> renamed = new HashMap<>();
		oldByTemplate.forEach((template, oldNames) -> {
			List<String> newNames = newByTemplate.get(template);
			if (newNames != null && oldNames.size() == 1 && newNames.size() == 1) {
				renamed.put(oldNames.get(0), newNames.get(0));
			}
		});
		return renamed;
	}

	private static Map<String, List<String>> groupUnmatched(Set<String> paths, Set<String> otherPaths) {
		Map<String, List<String>> byTemplate = new HashMap<>();
		for (String path : paths) {
			if (!otherPaths.contains(path)) {
				byTemplate.computeIfAbsent(PARAMETER.matcher(path).replaceAll("{}"), k -> new ArrayList<>()).add(path);
			}
		}
		return byTemplate;
	}

	/** Returns the new names of the parameters by their old names. */
	static Map<String, String> findRenamedParameters(String oldPath, String newPath) {
		Map<String, String> renamed = new LinkedHashMap<>();
		Matcher oldMatcher = PARAMETER.matcher(oldPath);
		Matcher newMatcher = PARAMETER.matcher(newPath);
		while (oldMatcher.find() && newMatcher.find()) {
			renamed.put(oldMatcher.group(1), newMatcher.group(1));
		}
		return renamed;
	}
}
