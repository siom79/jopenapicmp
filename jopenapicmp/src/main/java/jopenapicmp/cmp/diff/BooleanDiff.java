package jopenapicmp.cmp.diff;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.HasCompatibilityChanges;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

/**
 * Difference of a boolean attribute. An attribute that is missing in the specification has the value <code>false</code>.
 */
@Getter
@Setter
@ToString
public class BooleanDiff implements DiffModel, HasCompatibilityChanges {
	private boolean oldValue;
	private boolean newValue;
	private ChangeStatus changeStatus = ChangeStatus.UNCHANGED;
	private List<ApiCompatibilityChange> apiCompatibilityChanges = new ArrayList<>();

	public static BooleanDiff compare(boolean oldValue, boolean newValue) {
		BooleanDiff booleanDiff = new BooleanDiff();
		booleanDiff.setOldValue(oldValue);
		booleanDiff.setNewValue(newValue);
		booleanDiff.setChangeStatus(oldValue == newValue ? ChangeStatus.UNCHANGED : ChangeStatus.CHANGED);
		return booleanDiff;
	}

	public void addCompatibilityChange(ApiCompatibilityChange apiCompatibilityChange) {
		this.apiCompatibilityChanges.add(apiCompatibilityChange);
	}
}
