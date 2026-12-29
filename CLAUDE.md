# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

jopenapicmp compares two versions of an OpenAPI or AsyncAPI specification and rates the changes as backward/forward compatible. It is available as a CLI, a Java library and a Maven plugin.

## Commands

Build with JDK 11, 17 or 21 (the versions used by CI). The source level is Java 11.

```bash
mvn verify                                       # everything: tests, coverage check, integration test of the plugin
mvn test -pl jopenapicmp                         # unit tests of the core module
mvn test -pl jopenapicmp -Dtest='SchemaCompatibilityCheckTest#testSchemaPropertyAdded'   # single test
mvn test -pl jopenapicmp-maven-plugin -am -Dtest=JOpenApiCmpMojoTest -DfailIfNoTests=false   # tests of the plugin only

# after mvn package; the jar is in the target directory of the module, not in the one of the root
java -jar jopenapicmp/target/jopenapicmp-*-jar-with-dependencies.jar -o old.yaml -n new.yaml [--html-file report.html] [--fail-on-incompatible]
```

- `verify` fails if the line coverage of any class outside of `jopenapicmp/model` is below 50 % (JaCoCo).
- There is no linter.
- The core module uses JUnit 5 and AssertJ, the plugin JUnit 4 with `MojoRule`. The integration test of the plugin is `jopenapicmp-maven-plugin/src/it/simple-it`.

## Architecture

The pipeline is wired twice, in `Main` and in `JOpenApiCmpMojo`, so changes to it usually concern both:

`ApiParser` → `ApiComparator` → `ApiCompatibilityCheck` → `OutputProcessor` (YAML) / `HtmlReportRenderer`

**Parser** (`parser`): `ReferenceResolver` works on the Jackson tree and replaces each `$ref` by its content before the tree is mapped to the model, so the rest of the code hardly sees references. The exception are recursive references: they are kept, and `RecursiveReferenceLinker` sets the `target` of these schemas afterwards (only supported for schemas). Use `Reference.contentOf()` to get the content of an element that may be one. `Documents` handles references to other files; they are only read if the parser is created with a `FileLoader`. `new ApiParser()` must never access files, as it is meant for specifications of unknown origin.

**Model** (`model/openapi`, `model/asyncapi`): Lombok classes implementing `Model`. Both packages contain classes with the same names (`Schema`, `Operation`, ...).

**Diff** (`cmp/diff`): `ObjectDiff` compares two models generically by reflection over the declared fields:
- A new model field is compared and printed without further code if its type is `String`, `Integer`, `BigDecimal`, `boolean`, `List`, `Map` or a `Model`. Fields of other types are silently ignored.
- `transient` fields are excluded from the comparison.
- The results are stored in one map per type (`stringDiffs`, `objectDiffs`, `listDiffs`, ...) with the Java field name as key. The compatibility checks look them up by these strings, so renaming a model field breaks them without a compile error.
- `ListDiff` matches elements by reference, then by the field annotated with `@ListId`, `name` or `title`, otherwise by order. `PathMatcher` matches paths that differ only in parameter names.
- `ComparisonContext` keeps the comparison of recursive schemas finite and skips pairs without further changes.
- The `changeStatus` of a container does not reflect changes of its content: an `ObjectDiff` with changed attributes is still `UNCHANGED`.

**Compatibility checks** (`cmp/compat`): static methods that walk the diff tree and attach `ApiCompatibilityChange` values to its nodes. The entry points are `ChannelCompatibilityCheck` (AsyncAPI) and `PathCompatibilityCheck` (OpenAPI). `SchemaCompatibilityCheck` is shared; its `Usage` (`MESSAGE`, `REQUEST`, `RESPONSE`) selects between the `SCHEMA_*` rule and its `RESPONSE_*` counterpart, which is rated the other way round because clients read responses but write requests. For callbacks the roles are swapped.

**Output** (`output`): `OutputProcessor` writes to an `OutputSink`. The HTML report is separate: `HtmlReportModelBuilder` turns the diff into an `HtmlReport` (cards, groups, rows), which `HtmlReportRenderer` renders into a single file, inlining the CSS and JS from `src/main/resources/jopenapicmp/html`. Changes without a rule are shown as "Not rated".

Throw `JAsyncApiCmpUserException` for errors caused by the input: `Main` prints only its message, whereas other exceptions are logged with their stack trace. Both lead to exit code 2.

## Conventions

- A new `ApiCompatibilityChange` also has to be added to the table of incompatibilities in `README.md`.
- Describe user-visible changes in `src/site/markdown/ReleaseNotes.md` below the heading `<version> (unreleased)`. The release fails without this heading.
- `src/site/markdown/index.md` is the start page of the Maven site and duplicates large parts of `README.md`, including the table of incompatibilities; keep both in sync.
- The versions in the `*.md` files are those of the last release. `release.py` updates them during the release, so do not change them manually.
- Write clean code: expressive names for classes, methods and fields, small methods with a single responsibility, no duplication, and comments only where they explain the why.
- Provide a unit test for every change. Most tests compare inline YAML; see `TestUtil.compareOpenApiYaml` and `compareAsyncApiYaml`.
- `.editorconfig` describes the formatting (tabs for Java). Many existing files still use spaces, some both; follow the surrounding code instead of reformatting it.
- Releases are done by the GitHub action `release.yml`; the procedure is described in `README.md`.
