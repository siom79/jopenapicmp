package jopenapicmp.cli;

import jopenapicmp.JAsyncApiCmpUserException;
import jopenapicmp.config.Config;

import java.util.Stack;

public class CliParser {
    public static final String USAGE = "Usage: [-o <path> | --old <path>] [-n <path> | --new <path>] [--html-file <path>] [--fail-on-incompatible]\n" +
        "Exit codes: 0 = success, 1 = backward incompatible changes (only with --fail-on-incompatible), 2 = error";

    public Config parse(String[] args) {
        Config config = new Config();
        Stack<String> argStack = toStack(args);
        while (!argStack.empty()) {
            String arg = argStack.pop();
            if ("-o".equals(arg) || "--old".equals(arg)) {
                if (argStack.isEmpty()) {
                    throw new JAsyncApiCmpUserException("Missing argument for option -o/--old.");
                }
                String pop = argStack.pop();
                if (pop.startsWith("-")) {
                    throw new JAsyncApiCmpUserException("Missing argument for option -o/--old.");
                }
                config.setOldPath(pop);
            } else if ("-n".equals(arg) || "--new".equals(arg)) {
                if (argStack.isEmpty()) {
                    throw new JAsyncApiCmpUserException("Missing argument for option -n/--new.");
                }
                String pop = argStack.pop();
                if (pop.startsWith("-")) {
                    throw new JAsyncApiCmpUserException("Missing argument for option -n/--new.");
                }
                config.setNewPath(pop);
            } else if ("--html-file".equals(arg)) {
                if (argStack.isEmpty()) {
                    throw new JAsyncApiCmpUserException("Missing argument for option --html-file.");
                }
                String pop = argStack.pop();
                if (pop.startsWith("-")) {
                    throw new JAsyncApiCmpUserException("Missing argument for option --html-file.");
                }
                config.setHtmlFile(pop);
            } else if ("--fail-on-incompatible".equals(arg)) {
                config.setFailOnIncompatible(true);
            } else if ("-h".equals(arg) || "--help".equals(arg)) {
                config.setHelp(true);
            } else {
                throw new JAsyncApiCmpUserException("Unknown argument: " + arg + ". Try argument -h or --help.");
            }
        }
        return config;
    }

    private static Stack<String> toStack(String[] args) {
        Stack<String> argStack = new Stack<>();
        for (int i = args.length - 1; i >= 0; i--) {
            argStack.push(args[i]);
        }
        return argStack;
    }
}
