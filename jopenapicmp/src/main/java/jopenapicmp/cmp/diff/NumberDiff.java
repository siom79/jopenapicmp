package jopenapicmp.cmp.diff;

import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.HasCompatibilityChanges;
import jopenapicmp.model.Model;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ToString
public class NumberDiff implements DiffModel, HasCompatibilityChanges {
	private Model oldModel;
	private Model newModel;
	private BigDecimal oldValue;
	private BigDecimal newValue;
	private ChangeStatus changeStatus = ChangeStatus.UNCHANGED;
	private List<ApiCompatibilityChange> apiCompatibilityChanges = new ArrayList<>();

	public static NumberDiff compare(Model oldModel, Model newModel, BigDecimal oldValue, BigDecimal newValue) {
		NumberDiff numberDiff = new NumberDiff();
		numberDiff.setOldModel(oldModel);
		numberDiff.setNewModel(newModel);
		numberDiff.setOldValue(oldValue);
		numberDiff.setNewValue(newValue);
		if (oldValue == null && newValue == null) {
			numberDiff.setChangeStatus(ChangeStatus.UNCHANGED);
		} else if (oldValue == null) {
			numberDiff.setChangeStatus(ChangeStatus.ADDED);
		} else if (newValue == null) {
			numberDiff.setChangeStatus(ChangeStatus.REMOVED);
		} else {
			if (oldValue.compareTo(newValue) == 0) {
				numberDiff.setChangeStatus(ChangeStatus.UNCHANGED);
			} else {
				numberDiff.setChangeStatus(ChangeStatus.CHANGED);
			}
		}
		return numberDiff;
	}

	public boolean isNull() {
		return oldValue == null && newValue == null;
	}

	public void addCompatibilityChange(ApiCompatibilityChange apiCompatibilityChange) {
		this.apiCompatibilityChanges.add(apiCompatibilityChange);
	}
}
