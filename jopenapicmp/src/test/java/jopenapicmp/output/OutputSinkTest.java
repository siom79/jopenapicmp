package jopenapicmp.output;

import jopenapicmp.cmp.ChangeStatus;
import jopenapicmp.cmp.compat.HasCompatibilityChanges;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OutputSinkTest {

	/** Sinks written before the compatibility changes of objects and lists were passed must still be notified. */
	@Test
	void delegatesToMethodsWithoutCompatibilityChanges() {
		List<String> started = new ArrayList<>();
		OutputSink sink = new OutputSink() {
			@Override
			public void objectDiffStart(Indent indent, String key, ChangeStatus changeStatus) {
				started.add(key + " " + changeStatus);
			}

			@Override
			public void stringDiff(Indent indent, String key, String oldValue, String newValue, ChangeStatus changeStatus, HasCompatibilityChanges changes) {
			}

			@Override
			public void stringDiff(Indent indent, String name, String value, ChangeStatus changeStatus, HasCompatibilityChanges changes) {
			}

			@Override
			public void integerDiff(Indent indent, String name, Integer oldValue, Integer newValue, ChangeStatus changeStatus, HasCompatibilityChanges changes) {
			}

			@Override
			public void mapDiffStart(Indent indent, String key, ChangeStatus changeStatus) {
			}

			@Override
			public void mapDiffEntry(Indent indent, String key, ChangeStatus changeStatus, HasCompatibilityChanges changes) {
			}

			@Override
			public void listDiffStart(Indent indent, String key, ChangeStatus changeStatus) {
				started.add(key + " " + changeStatus);
			}

			@Override
			public void listDiffEntryString(Indent indent, Object s, ChangeStatus changeStatus, HasCompatibilityChanges changes) {
			}

			@Override
			public void listDiffEntryMap(Indent indent) {
			}

			@Override
			public void listDiffModelStart(Indent indent) {
				started.add("-");
			}
		};

		sink.objectDiffStart(new Indent(0, false), "get", ChangeStatus.ADDED, null);
		sink.listDiffStart(new Indent(0, false), "enum", ChangeStatus.REMOVED, null);
		boolean sameLine = sink.listDiffModelStart(new Indent(0, false), ChangeStatus.ADDED, null);

		assertThat(started).containsExactly("get ADDED", "enum REMOVED", "-");
		assertThat(sameLine).isTrue();
	}
}
