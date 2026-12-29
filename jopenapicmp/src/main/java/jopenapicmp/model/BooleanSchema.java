package jopenapicmp.model;

/**
 * JSON schema allows <code>true</code> and <code>false</code> in place of a schema: any value or no value at all is valid.
 */
public interface BooleanSchema {

	/** @return <code>true</code>, <code>false</code> or null if this is a schema with attributes */
	String getBooleanSchema();

	/** Returns the boolean the given element consists of or null. */
	static String of(Object element) {
		return element instanceof BooleanSchema ? ((BooleanSchema) element).getBooleanSchema() : null;
	}
}
