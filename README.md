# jopenapicmp

jopenapicmp is a tool to compare two versions of an [OpenAPI](https://swagger.io/specification/) or 
an [asyncapi](https://www.asyncapi.com/) specification:

```bash
java -jar jopenapicmp/target/jopenapicmp-1.0.0-jar-with-dependencies.jar -o old.yaml -n new.yaml
```
A read-to-use jar file with all dependencies can be downloaded from the Maven Central Repository [here](https://repo1.maven.org/maven2/io/github/siom79/jopenapicmp/jopenapicmp/1.0.0/jopenapicmp-1.0.0-jar-with-dependencies.jar).

It can also be used as a library:
```java
ApiParser parser = new ApiParser();
OpenApi oldApi = (OpenApi) parser.parse(oldFile, "old.yaml");
OpenApi newApi = (OpenApi) parser.parse(newFile, "new.yaml");

ApiComparator comparator = new ApiComparator();
ObjectDiff objectDiff = comparator.compare(oldApi, newApi);
```
jopenapicmp is available in the Maven Central Repository:
[![maven](https://img.shields.io/maven-central/v/io.github.siom79.jopenapicmp/jopenapicmp?color=green)](https://central.sonatype.com/artifact/io.github.siom79.jopenapicmp/jopenapicmp)
```xml
<dependency>
  <groupId>io.github.siom79.jopenapicmp</groupId>
  <artifactId>jopenapicmp</artifactId>
  <version>1.0.0</version>
</dependency>
```
A maven plugin allows you to integrate the checks into your build:
```xml
<build>
	<plugins>
		<plugin>
			<groupId>io.github.siom79.jopenapicmp</groupId>
			<artifactId>jopenapicmp-maven-plugin</artifactId>
			<version>1.0.0</version>
			<executions>
				<execution>
					<id>cmp</id>
					<phase>verify</phase>
					<goals>
						<goal>jopenapicmp</goal>
					</goals>
					<configuration>
						<oldVersion>
							<file>old_2.6.0.yaml</file>
						</oldVersion>
						<newVersion>
							<file>new_2.6.0.yaml</file>
						</newVersion>
					</configuration>
				</execution>
			</executions>
		</plugin>
	</plugins>
</build>
```

## Motivation

Every time you release a new version of an API defined by an OpenApi or asyncapi specification,
you need to check if only these things have changed that you wanted to change.
Probably you also have to inform the clients of the API about and changes and want
to document them.

Without the appropriate tooling, this task is tedious and error-prone.
This tool/library helps you to determine the differences between two versions of
an asyncapi specification.

## Features

- Java API to parse OpenAPI and async API specifications
- Comparison of two parsed API specifications
- Differences can be printed out as simple YAML diff format
- HTML report
- Check for incompatibilities

### Planned features

Development of this tool is not completed, yet. Hence, there are a lot of planned
features:

- Evaluation of more changes as breaking or not-breaking
- Gradle plugin

## Online

You can try it out online [here](https://www.japicmp.de/).

## Usage

To use the tool you can clone the repository, build the tool and run it:

```bash
git clone https://github.com/siom79/jopenapicmp.git
cd jopenapicmp
mvn package
java -jar jopenapicmp/target/jopenapicmp-1.0.0-jar-with-dependencies.jar -o old.yaml -n new.yaml
```

Sample output (old values and incompatibilities are printed as comment):

```yaml
asyncapi: 2.6.0 # ===
id: https://github.com/siom79/jopenapicmp # ===
info: # ===
  description: This is a sample app. # ===
  termsOfService: https://asyncapi.org/terms/ # ===
  title: AsyncAPI Sample App # ===
  version: 1.0.0 # *** old: 0.1.0
  license: # ===
    name: Apache 2.0 # ===
    url: https://www.apache.org/licenses/LICENSE-2.0.html # ===
  contact: # ===
    name: API Support # ===
    url: https://www.asyncapi.org/support # ===
    email: support@asyncapi.org # *** old: team@asyncapi.org
servers: # ===
  development: # ===
    protocol: amqp # ===
    description: Development AMQP broker. # ===
    protocolVersion: 0-9-1 # ===
    url: localhost:5672 # ===
    tags: # ===
      - name: env:development # ===
        description: This environment is meant for developers to run their own tests. # ===
  staging: # ===
    protocol: amqp # ===
    description: RabbitMQ broker. Use the `env` variable to point to either `production` or `staging`. # *** old: RabbitMQ broker. Use the `env` variable to point to either `production`.
    url: rabbitmq.in.mycompany.com:5672 # ===
    variables: # ===
      env: # ===
        description: Environment to connect to. It can be either `production` or `staging`. # ===
        enums: # ===
          - production # ===
          - staging # ===
    tags: # +++
      - name: env:staging # +++
        description: This environment is meant for staging. # +++
defaultContentType: application/json # ===
channels: # ===
  userSignedUp: # ===
    subscribe: # ===
      summary: Action to sign a user up. # ===
      operationId: userSignup # ===
      description: A longer description # ===
      message: # ===
        contentType: application/json # ===
        headers: # ===
          format: object # ===
          properties: # ===
            correlationId: # ===
              description: Correlation ID set by application # ===
              format: string # ===
            applicationInstanceId: # ===
              description: Unique identifier for a given instance of the publishing application # ===
              format: string # ===
        payload: # ===
          format: object # ===
          properties: # ===
            role: # +++, compatibility change: SCHEMA_PROPERTY_ADDED
              format: string # +++
            user: # ===
              format: string # ===
[...]
```

### HTML report

The option `--html-file` additionally writes a report as a single HTML file without external dependencies:

```bash
java -jar jopenapicmp/target/jopenapicmp-1.0.0-jar-with-dependencies.jar -o old.yaml -n new.yaml --html-file report.html
```

It contains a section for each changed operation or channel with search, filters and a light and a dark theme. Changes of
components show the most severe rating of the places where they are used, with links to these places.

![HTML report with the summary, the list of changed sections and the incompatible changes of an operation](src/site/resources/images/html-report.png)

The maven plugin writes the report to `target/jopenapicmp.html`. Set the parameter `skipHtmlReport` (property
`jopenapicmp.skipHtmlReport`) to `true` to turn it off.

### Exit codes

| Exit code | Meaning |
|-----------|---------|
| 0 | success |
| 1 | backward incompatible changes have been found (only with the option `--fail-on-incompatible`) |
| 2 | error, e.g. a file cannot be read or an argument is unknown |

```bash
java -jar jopenapicmp/target/jopenapicmp-1.0.0-jar-with-dependencies.jar -o old.yaml -n new.yaml --fail-on-incompatible
```

Set the parameter `failOnIncompatible` (property `jopenapicmp.failOnIncompatible`) of the maven plugin to `true` to let the
build fail in this case. The reports are written nevertheless.

### Incompatibilities

For OpenAPI, backward compatible means that existing clients keep working with the new version. The rules `RESPONSE_*` apply
to data that clients read, the rules `SCHEMA_*` to data that clients write and to messages of asyncapi.

Changes that are not covered by one of these rules are shown as "Not rated" in the HTML report.

The following incompatibilities are detected:

| Incompatibility                  | Backward compatible | Forward compatible |
|----------------------------------| ------------------- | ------------------ |
| CHANNEL_ADDED                    |true | true |
| CHANNEL_REMOVED                  |false | false |
| OPERATION_OPERATION_ID_CHANGED   |false | false |
| MESSAGE_MESSAGE_ID_CHANGED       |false | false |
| MESSAGE_CONTENT_TYPE_CHANGED     |false | false |
| MESSAGE_SCHEMA_FORMAT_CHANGED    |false | false |
| SCHEMA_TYPE_CHANGED              |false | false |
| SCHEMA_PROPERTY_ADDED            |true | true |
| SCHEMA_PROPERTY_REMOVED          |true | true |
| SCHEMA_PROPERTY_REQUIRED_ADDED   |false | true |
| SCHEMA_PROPERTY_REQUIRED_REMOVED |true | false |
| SCHEMA_MIN_LENGTH_INCREASED      |false|true|
| SCHEMA_MIN_LENGTH_DECREASED      |true | false |
| SCHEMA_MAX_LENGTH_INCREASED      |true | false |
| SCHEMA_MAX_LENGTH_DECREASED      |false|true|
| PATH_ADDED | true | true |
| PATH_REMOVED | false | false |
| OPERATION_ADDED | true | true |
| OPERATION_REMOVED | false | false |
| PARAMETER_ADDED | true | true |
| PARAMETER_REQUIRED_ADDED | false | true |
| PARAMETER_REMOVED | false | false |
| PARAMETER_BECAME_REQUIRED | false | true |
| PARAMETER_BECAME_OPTIONAL | true | false |
| REQUEST_BODY_ADDED | true | true |
| REQUEST_BODY_REQUIRED_ADDED | false | true |
| REQUEST_BODY_REMOVED | false | false |
| REQUEST_BODY_BECAME_REQUIRED | false | true |
| REQUEST_BODY_BECAME_OPTIONAL | true | false |
| RESPONSE_ADDED | true | true |
| RESPONSE_REMOVED | false | false |
| MEDIA_TYPE_ADDED | true | true |
| MEDIA_TYPE_REMOVED | false | true |
| RESPONSE_PROPERTY_REMOVED | false | true |
| RESPONSE_PROPERTY_REQUIRED_ADDED | true | false |
| RESPONSE_PROPERTY_REQUIRED_REMOVED | false | true |
| RESPONSE_MIN_LENGTH_INCREASED | true | false |
| RESPONSE_MIN_LENGTH_DECREASED | false | true |
| RESPONSE_MAX_LENGTH_INCREASED | false | true |
| RESPONSE_MAX_LENGTH_DECREASED | true | false |
| SCHEMA_MINIMUM_INCREASED | false | true |
| SCHEMA_MINIMUM_DECREASED | true | false |
| SCHEMA_MAXIMUM_INCREASED | true | false |
| SCHEMA_MAXIMUM_DECREASED | false | true |
| SCHEMA_ENUM_VALUE_ADDED | true | false |
| SCHEMA_ENUM_VALUE_REMOVED | false | true |
| RESPONSE_MINIMUM_INCREASED | true | false |
| RESPONSE_MINIMUM_DECREASED | false | true |
| RESPONSE_MAXIMUM_INCREASED | false | true |
| RESPONSE_MAXIMUM_DECREASED | true | false |
| RESPONSE_ENUM_VALUE_ADDED | false | true |
| RESPONSE_ENUM_VALUE_REMOVED | true | false |
| SCHEMA_TYPE_EXTENDED | true | false |
| SCHEMA_TYPE_RESTRICTED | false | true |
| RESPONSE_TYPE_EXTENDED | false | true |
| RESPONSE_TYPE_RESTRICTED | true | false |
| SCHEMA_ENUM_ADDED | false | true |
| SCHEMA_ENUM_REMOVED | true | false |
| RESPONSE_ENUM_ADDED | true | false |
| RESPONSE_ENUM_REMOVED | false | true |
| SCHEMA_PATTERN_CHANGED | false | false |
| SCHEMA_PATTERN_ADDED | false | true |
| SCHEMA_PATTERN_REMOVED | true | false |
| RESPONSE_PATTERN_ADDED | true | false |
| RESPONSE_PATTERN_REMOVED | false | true |
| SCHEMA_FORMAT_CHANGED | false | false |
| SCHEMA_FORMAT_EXTENDED | true | false |
| SCHEMA_FORMAT_RESTRICTED | false | true |
| RESPONSE_FORMAT_EXTENDED | false | true |
| RESPONSE_FORMAT_RESTRICTED | true | false |
| SCHEMA_MIN_ITEMS_INCREASED | false | true |
| SCHEMA_MIN_ITEMS_DECREASED | true | false |
| SCHEMA_MAX_ITEMS_INCREASED | true | false |
| SCHEMA_MAX_ITEMS_DECREASED | false | true |
| RESPONSE_MIN_ITEMS_INCREASED | true | false |
| RESPONSE_MIN_ITEMS_DECREASED | false | true |
| RESPONSE_MAX_ITEMS_INCREASED | false | true |
| RESPONSE_MAX_ITEMS_DECREASED | true | false |
| SCHEMA_ALTERNATIVES_CHANGED | false | false |
| SCHEMA_ALTERNATIVE_ADDED | true | false |
| SCHEMA_ALTERNATIVE_REMOVED | false | true |
| RESPONSE_ALTERNATIVE_ADDED | false | true |
| RESPONSE_ALTERNATIVE_REMOVED | true | false |
| RESPONSE_HEADER_ADDED | true | true |
| RESPONSE_HEADER_REMOVED | false | true |
| RESPONSE_HEADER_BECAME_REQUIRED | true | false |
| RESPONSE_HEADER_BECAME_OPTIONAL | false | true |
| SECURITY_CHANGED | false | false |
| SECURITY_RESTRICTED | false | true |
| SECURITY_RELAXED | true | false |
| PATH_PARAMETER_RENAMED | true | true |
| SCHEMA_ADDITIONAL_PROPERTIES_EXTENDED | true | false |
| SCHEMA_ADDITIONAL_PROPERTIES_RESTRICTED | false | true |
| RESPONSE_ADDITIONAL_PROPERTIES_ALLOWED | true | true |
| RESPONSE_ADDITIONAL_PROPERTIES_EXTENDED | false | true |
| RESPONSE_ADDITIONAL_PROPERTIES_RESTRICTED | true | false |
| SCHEMA_UNIQUE_ITEMS_ADDED | false | true |
| SCHEMA_UNIQUE_ITEMS_REMOVED | true | false |
| RESPONSE_UNIQUE_ITEMS_ADDED | true | false |
| RESPONSE_UNIQUE_ITEMS_REMOVED | false | true |
| SCHEMA_MIN_PROPERTIES_INCREASED | false | true |
| SCHEMA_MIN_PROPERTIES_DECREASED | true | false |
| SCHEMA_MAX_PROPERTIES_INCREASED | true | false |
| SCHEMA_MAX_PROPERTIES_DECREASED | false | true |
| RESPONSE_MIN_PROPERTIES_INCREASED | true | false |
| RESPONSE_MIN_PROPERTIES_DECREASED | false | true |
| RESPONSE_MAX_PROPERTIES_INCREASED | false | true |
| RESPONSE_MAX_PROPERTIES_DECREASED | true | false |
| SCHEMA_MULTIPLE_OF_CHANGED | false | false |
| SCHEMA_MULTIPLE_OF_EXTENDED | true | false |
| SCHEMA_MULTIPLE_OF_RESTRICTED | false | true |
| RESPONSE_MULTIPLE_OF_EXTENDED | false | true |
| RESPONSE_MULTIPLE_OF_RESTRICTED | true | false |
| SCHEMA_CONST_CHANGED | false | false |
| SCHEMA_CONST_ADDED | false | true |
| SCHEMA_CONST_REMOVED | true | false |
| RESPONSE_CONST_ADDED | true | false |
| RESPONSE_CONST_REMOVED | false | true |
| SCHEMA_DISCRIMINATOR_CHANGED | false | false |
| SCHEMA_PROPERTY_READ_ONLY_ADDED | false | true |
| SCHEMA_PROPERTY_READ_ONLY_REMOVED | true | false |
| RESPONSE_PROPERTY_WRITE_ONLY_ADDED | false | true |
| RESPONSE_PROPERTY_WRITE_ONLY_REMOVED | true | false |
| PARAMETER_LOCATION_CHANGED | false | false |
| PARAMETER_SERIALIZATION_CHANGED | false | false |
| PARAMETER_EMPTY_VALUE_ALLOWED | true | false |
| PARAMETER_EMPTY_VALUE_DISALLOWED | false | true |
| RESPONSE_HEADER_SERIALIZATION_CHANGED | false | false |
| SECURITY_SCHEME_CHANGED | false | false |
| SECURITY_FLOW_ADDED | true | false |
| SECURITY_FLOW_REMOVED | false | true |
| CALLBACK_ADDED | true | true |
| CALLBACK_REMOVED | false | true |
| CALLBACK_DATA_BECAME_REQUIRED | true | false |
| CALLBACK_DATA_BECAME_OPTIONAL | false | true |

A limit, `pattern`, `format` or `enum` that is introduced is rated like a more restrictive one. `SCHEMA_ALTERNATIVE*` and
`RESPONSE_ALTERNATIVE*` are changes of `oneOf` and `anyOf`. The names of path parameters are not relevant: `/users/{id}`
and `/users/{userId}` are the same path. The security requirements of the whole specification are considered for operations
without own requirements. A security scheme is rated if an operation requires it in both versions.

A `const` is treated like an `enum` with a single value, hence replacing one by the other is only rated if the allowed values
differ. Exclusive limits are rated by the rules `*_MINIMUM_*` and `*_MAXIMUM_*`. Clients receive the requests of callbacks, hence the
rules `RESPONSE_*` apply to these requests and the rules `SCHEMA_*` to the responses.

### References to other files

References to other files, e.g. `$ref: 'schemas/pet.yaml#/Pet'`, are followed by the command line tool and the maven plugin.
They are relative to the file that contains them. References to URLs are not supported.

The Java API only reads other files if the parser is created with `new ApiParser(new FileLoader())`. Do not use it for
specifications of unknown origin, as they can refer to any file.

## Contributions

Pull requests are welcome, but please follow these rules:

* The basic editor settings (indentation, newline, etc.) are described in the `.editorconfig` file (see [EditorConfig](http://editorconfig.org/)).
* Provide a unit test for every change.
* Name classes/methods/fields expressively.
* Fork the repo and create a pull request (see [GitHub Flow](https://guides.github.com/introduction/flow/index.html)).

## Release

This is the release procedure:
* Describe the changes in `src/site/markdown/ReleaseNotes.md` below the heading `<version> (unreleased)` and merge them into `main` with a pull request.
* Run the release [Action](https://github.com/siom79/jopenapicmp/actions/workflows/release.yml) with the version to release. It
    * creates the branch `release/<version>` from the selected branch, which has to be `main`,
    * updates the version in the `*.md` files and sets the release date in the release notes,
    * creates the tag and sets the next snapshot version on this branch,
    * uploads the signed artifacts to the Central Portal,
    * creates a draft of the GitHub release with the release notes and the jar file with all dependencies,
    * creates a pull request from the release branch to `main`.
* Login to the [Central Portal](https://central.sonatype.com/publishing/deployments), check the uploaded artifacts and publish them.
* Publish the draft of the [GitHub release](https://github.com/siom79/jopenapicmp/releases).
* Merge the pull request with "Create a merge commit" and delete the release branch. Do not squash or rebase it: the tag has to be
  reachable from `main`, as the next release determines the last version from it.
* Update maven site report with [Action](https://github.com/siom79/jopenapicmp/actions/workflows/mvn-site.yml).
  Select the tag of the release under "Use workflow from", otherwise the site is built from `main` with the next snapshot version.

If the release fails or is not to be published, drop the deployment in the Central Portal and delete the draft of the GitHub release,
the pull request, the branch `release/<version>` and the tag `jopenapicmp-base-<version>`, as far as they exist. `main` is unchanged,
so the action can be run again.
