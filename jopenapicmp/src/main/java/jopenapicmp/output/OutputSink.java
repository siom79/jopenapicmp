package jopenapicmp.output;

import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.HasCompatibilityChanges;

public interface OutputSink {
    void stringDiff(Indent indent, String key, String oldValue, String newValue, ChangeStatus changeStatus, HasCompatibilityChanges hasCompatibilityChanges);

    void stringDiff(Indent indent, String name, String value, ChangeStatus changeStatus, HasCompatibilityChanges hasCompatibilityChanges);

	void integerDiff(Indent indent, String name, Integer oldValue, Integer newValue, ChangeStatus changeStatus, HasCompatibilityChanges hasCompatibilityChanges);

	void mapDiffStart(Indent indent, String key, ChangeStatus changeStatus);

	void mapDiffEntry(Indent indent, String key, ChangeStatus changeStatus, HasCompatibilityChanges hasCompatibilityChanges);

	void listDiffStart(Indent indent, String key, ChangeStatus changeStatus);

	void listDiffEntryString(Indent indent, Object s, ChangeStatus changeStatus, HasCompatibilityChanges hasCompatibilityChanges);

	void listDiffEntryMap(Indent incDefault);

    void listDiffModelStart(Indent indent);

	default void listDiffStart(Indent indent, String key, ChangeStatus changeStatus, HasCompatibilityChanges hasCompatibilityChanges) {
		listDiffStart(indent, key, changeStatus);
	}

	/**
	 * Starts an element of a list that has compatibility changes itself.
	 *
	 * @return true if the first attribute of the element follows in the same line
	 */
	default boolean listDiffModelStart(Indent indent, ChangeStatus changeStatus, HasCompatibilityChanges hasCompatibilityChanges) {
		listDiffModelStart(indent);
		return true;
	}

    void objectDiffStart(Indent indent, String key, ChangeStatus changeStatus);

	default void objectDiffStart(Indent indent, String key, ChangeStatus changeStatus, HasCompatibilityChanges hasCompatibilityChanges) {
		objectDiffStart(indent, key, changeStatus);
	}
}
