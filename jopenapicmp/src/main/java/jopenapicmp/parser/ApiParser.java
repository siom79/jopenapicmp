package jopenapicmp.parser;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import jopenapicmp.JAsyncApiCmpUserException;
import jopenapicmp.loader.FileLoader;
import jopenapicmp.model.Api;
import jopenapicmp.model.asyncapi.AsyncApi;
import jopenapicmp.model.openapi.OpenApi;
import org.yaml.snakeyaml.LoaderOptions;

import java.io.IOException;

public class ApiParser {

    private enum Format {
        JSON, YAML
    }

	/** The default of SnakeYAML (3 MiB) is too small for large specifications, no limit would be unsafe for unknown ones. */
	private static final int MAX_YAML_CODE_POINTS = 50_000_000;

	/** null if the specification must not refer to other files */
	private final FileLoader fileLoader;

	/**
	 * Creates a parser that does not access any files. References to other files are errors, hence it is suited for
	 * specifications of unknown origin.
	 */
	public ApiParser() {
		this(null);
	}

	/**
	 * Creates a parser that follows references to other files. The path passed to {@link #parse(byte[], String)} has to be
	 * the location of the specification, as the references are relative to it.
	 */
	public ApiParser(FileLoader fileLoader) {
		this.fileLoader = fileLoader;
	}

    public Api parse(byte[] file, String filePath) {
        Format format = detectFormat(file);
		Api api;
        if (format == Format.JSON) {
			api = parseJson(file, filePath);
        } else {
			api = parseYaml(file, filePath);
        }
        return api;
    }

	private Class<? extends Api> detectType(JsonNode rootNode) {
		if (rootNode.isObject()) {
			ObjectNode objectNode = (ObjectNode) rootNode;
			JsonNode value = objectNode.findValue("asyncapi");
			if (value != null) {
				return AsyncApi.class;
			}
			value = objectNode.findValue("openapi");
			if (value != null) {
				return OpenApi.class;
			}
		}
		throw new JAsyncApiCmpUserException("Could not detect ASyncApi or OpenApi format: missing top-level property " +
			"'asyncapi' or 'openapi'.");
	}

	Api parseYaml(byte[] file, String filePath) {
        ObjectMapper mapper = createYamlMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.registerModule(new SimpleModule().addDeserializer(Integer.class, new CountDeserializer()));
        try {
            return read(mapper, file, filePath);
        } catch (Exception e) {
            throw new JAsyncApiCmpUserException("Failed to parse YAML (" + filePath + "): " + e.getMessage(), e);
        }
    }

	Api parseJson(byte[] file, String filePath) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.registerModule(new SimpleModule().addDeserializer(Integer.class, new CountDeserializer()));
        try {
            return read(mapper, file, filePath);
        } catch (Exception e) {
            throw new JAsyncApiCmpUserException("Failed to parse JSON (" + filePath + "): " + e.getMessage(), e);
        }
    }

	private Api read(ObjectMapper mapper, byte[] file, String filePath) throws IOException {
		JsonNode jsonNode = mapper.readTree(file);
		Documents documents = fileLoader == null ? new Documents(jsonNode) : new Documents(jsonNode, filePath, this::readExternalDocument);
		ReferenceResolver resolver = new ReferenceResolver();
		resolver.resolveRefs(documents);
		Api api = mapper.treeToValue(jsonNode, detectType(jsonNode));
		if (!resolver.getRecursiveReferences().isEmpty()) {
			new RecursiveReferenceLinker(mapper, documents, resolver.getRecursiveReferences()).link(api);
		}
		return api;
	}

	private JsonNode readExternalDocument(String path) {
		byte[] file = fileLoader.loadFileFromDisc(path);
		ObjectMapper mapper = detectFormat(file) == Format.JSON ? new ObjectMapper() : createYamlMapper();
		try {
			return mapper.readTree(file);
		} catch (IOException e) {
			throw new JAsyncApiCmpUserException("Failed to parse " + path + ": " + e.getMessage(), e);
		}
	}

	private static ObjectMapper createYamlMapper() {
		LoaderOptions loaderOptions = new LoaderOptions();
		loaderOptions.setCodePointLimit(MAX_YAML_CODE_POINTS);
		return new YAMLMapper(YAMLFactory.builder().loaderOptions(loaderOptions).build());
	}

    private Format detectFormat(byte[] file) {
        for (byte b : file) {
            char c = (char) b;
            if (!Character.isWhitespace(c)) {
                if (c == '{') {
                    return Format.JSON;
                } else {
                    return Format.YAML;
                }
            }
        }
        throw new JAsyncApiCmpUserException("Could not detect YAML or JSON format.");
    }
}
