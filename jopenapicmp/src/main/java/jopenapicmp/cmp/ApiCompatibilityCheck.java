package jopenapicmp.cmp;

import jopenapicmp.cmp.compat.ChannelCompatibilityCheck;
import jopenapicmp.cmp.compat.PathCompatibilityCheck;
import jopenapicmp.cmp.diff.ObjectDiff;

public class ApiCompatibilityCheck {

	public ObjectDiff check(ObjectDiff objectDiff) {
		ChannelCompatibilityCheck.check(objectDiff);
		PathCompatibilityCheck.check(objectDiff);
		return objectDiff;
	}
}
