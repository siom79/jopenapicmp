package jopenapicmp;

import jopenapicmp.cli.CliParser;
import jopenapicmp.cmp.ApiComparator;
import jopenapicmp.cmp.ApiCompatibilityChange;
import jopenapicmp.cmp.ApiCompatibilityCheck;
import jopenapicmp.cmp.diff.ObjectDiff;
import jopenapicmp.config.Config;
import jopenapicmp.config.ConfigValidator;
import jopenapicmp.loader.FileLoader;
import jopenapicmp.model.Api;
import jopenapicmp.model.asyncapi.AsyncApi;
import jopenapicmp.model.openapi.OpenApi;
import jopenapicmp.output.OutputProcessor;
import jopenapicmp.output.StdoutOutputSink;
import jopenapicmp.output.html.HtmlReportRenderer;
import jopenapicmp.parser.ApiParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Main {
    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

    static final int SUCCESS = 0;
    static final int INCOMPATIBLE = 1;
    static final int ERROR = 2;

    public static void main(String[] args) {
        int exitCode = run(args);
        if (exitCode != SUCCESS) {
            System.exit(exitCode);
        }
    }

    static int run(String[] args) {
        try {
            CliParser cliParser = new CliParser();
            Config config = cliParser.parse(args);
            if (config.isHelp()) {
                System.out.println(CliParser.USAGE);
                return SUCCESS;
            }
            ConfigValidator configValidator = new ConfigValidator();
            configValidator.validate(config);
            ObjectDiff diff = getObjectDiff(config);
            StdoutOutputSink stdoutOutputTracker = new StdoutOutputSink();
            OutputProcessor stdoutYamlOutput = new OutputProcessor(stdoutOutputTracker);
            stdoutYamlOutput.process(diff);
            System.out.println(stdoutOutputTracker);
            if (config.getHtmlFile() != null) {
                writeHtmlReport(config, diff);
            }
            if (config.isFailOnIncompatible()) {
                Set<ApiCompatibilityChange> changes = ApiCompatibilityCheck.findBackwardIncompatibleChanges(diff);
                if (!changes.isEmpty()) {
                    System.err.println("Found backward incompatible changes: " + changes);
                    return INCOMPATIBLE;
                }
            }
            return SUCCESS;
        } catch (JAsyncApiCmpUserException e) {
            System.err.println(e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Execution failed: " + e.getMessage(), e);
        }
        return ERROR;
    }

	private static void writeHtmlReport(Config config, ObjectDiff diff) {
		String html = HtmlReportRenderer.render(diff, config.getOldPath(), config.getNewPath());
		try {
			Files.write(Paths.get(config.getHtmlFile()), html.getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			throw new JAsyncApiCmpUserException("Failed to write HTML report to " + config.getHtmlFile() + ": " + e, e);
		}
	}

	private static ObjectDiff getObjectDiff(Config config) {
		FileLoader fileLoader = new FileLoader();
		byte[] oldFile = fileLoader.loadFileFromDisc(config.getOldPath());
		byte[] newFile = fileLoader.loadFileFromDisc(config.getNewPath());
		ApiParser apiParser = new ApiParser(fileLoader);
		Api oldApi = apiParser.parse(oldFile, config.getOldPath());
		Api newApi = apiParser.parse(newFile, config.getNewPath());
		ApiComparator comparator = new ApiComparator();
		ObjectDiff objectDiff;
		if (oldApi instanceof AsyncApi && newApi instanceof AsyncApi) {
			objectDiff = comparator.compare((AsyncApi) oldApi, (AsyncApi) newApi);
		} else if (oldApi instanceof OpenApi && newApi instanceof OpenApi) {
			objectDiff = comparator.compare((OpenApi) oldApi, (OpenApi) newApi);
		} else {
			throw new JAsyncApiCmpUserException("Unable to compare AsyncApi vs. OpenApi.");
		}
		ApiCompatibilityCheck apiCompatibilityCheck = new ApiCompatibilityCheck();
		objectDiff = apiCompatibilityCheck.check(objectDiff);
		return objectDiff;
	}
}
