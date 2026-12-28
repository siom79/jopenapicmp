package jopenapicmp.parser;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jopenapicmp.JAsyncApiCmpUserException;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * The specification and the files it refers to. References to other files are rewritten such that they are relative to the
 * specification, no matter which file contains them: <code>common/types.yaml#/Id</code>. References to the specification
 * itself start with <code>#</code>.
 */
class Documents {
	private static final String REF = "$ref";
	/** a single letter is a drive */
	private static final Pattern URL = Pattern.compile("[a-zA-Z][a-zA-Z0-9+.-]+:.*");
	private final JsonNode rootNode;
	private final Path rootPath;
	private final Function<String, JsonNode> reader;
	private final Map<String, JsonNode> externalDocuments = new HashMap<>();

	/** A specification that must not refer to other files. */
	Documents(JsonNode rootNode) {
		this.rootNode = rootNode;
		this.rootPath = null;
		this.reader = null;
	}

	/** @param reader reads the file with the given path */
	Documents(JsonNode rootNode, String rootPath, Function<String, JsonNode> reader) {
		this.rootNode = rootNode;
		this.rootPath = Paths.get(rootPath).toAbsolutePath().normalize();
		this.reader = reader;
		rewriteReferences(rootNode, this.rootPath);
	}

	JsonNode getRootNode() {
		return rootNode;
	}

	static String referenceOf(JsonNode node) {
		JsonNode reference = node.isObject() ? node.get(REF) : null;
		return reference != null && reference.isTextual() ? reference.textValue() : null;
	}

	JsonNode find(String reference) {
		int hash = reference.indexOf('#');
		String file = hash < 0 ? reference : reference.substring(0, hash);
		String pointer = hash < 0 ? "" : reference.substring(hash + 1);
		if (file.isEmpty() && pointer.isEmpty()) {
			throw new JAsyncApiCmpUserException("Reference too short: " + reference);
		}
		JsonNode document = file.isEmpty() ? rootNode : externalDocument(file, reference);
		JsonNode target = document.at(pointer);
		if (target.isMissingNode()) {
			target = document.at(decode(pointer));
		}
		if (target.isMissingNode()) {
			throw new JAsyncApiCmpUserException("Unresolvable reference: " + reference);
		}
		return target;
	}

	private JsonNode externalDocument(String file, String reference) {
		if (URL.matcher(file).matches()) {
			throw new JAsyncApiCmpUserException("References to URLs are not supported: " + reference);
		}
		if (reader == null) {
			throw new JAsyncApiCmpUserException("References to other files are not supported here: " + reference);
		}
		JsonNode document = externalDocuments.get(file);
		if (document == null) {
			Path path = rootPath.resolveSibling(file).normalize();
			document = reader.apply(path.toString());
			rewriteReferences(document, path);
			externalDocuments.put(file, document);
		}
		return document;
	}

	private void rewriteReferences(JsonNode node, Path documentPath) {
		String reference = referenceOf(node);
		if (reference != null && !URL.matcher(reference).matches()) {
			((ObjectNode) node).put(REF, rewrite(reference, documentPath));
		}
		for (JsonNode child : node) {
			rewriteReferences(child, documentPath);
		}
	}

	private String rewrite(String reference, Path documentPath) {
		int hash = reference.indexOf('#');
		String file = hash < 0 ? reference : reference.substring(0, hash);
		String pointer = hash < 0 ? "" : reference.substring(hash + 1);
		Path target = file.isEmpty() ? documentPath : documentPath.resolveSibling(decode(file)).normalize();
		if (target.equals(rootPath)) {
			return "#" + pointer;
		}
		boolean sameFileSystemRoot = target.getRoot().equals(rootPath.getRoot());
		String name = (sameFileSystemRoot ? rootPath.getParent().relativize(target) : target).toString().replace('\\', '/');
		return pointer.isEmpty() ? name : name + "#" + pointer;
	}

	/** References are URIs, e.g. <code>%7B</code> is a curly bracket. */
	private static String decode(String text) {
		try {
			return URLDecoder.decode(text.replace("+", "%2B"), StandardCharsets.UTF_8);
		} catch (IllegalArgumentException e) {
			return text;
		}
	}
}
