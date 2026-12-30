Versions
========

The following versions of jopenapicmp are available:

1.0.1 (unreleased)
------------------
* Fixed: YAML files with more than 3 MB could not be parsed, the limit is now 50 million characters

1.0.0 (2026-12-29)
------------------
* Recursive schemas are supported
* Option `--fail-on-incompatible` and parameter `failOnIncompatible` of the maven plugin
* The exit code is 2 if an error occurs, unknown arguments are errors
* Paths that differ only in the names of their parameters are the same path
* Compatibility rules for `pattern`, `format`, `minItems`, `maxItems`, `nullable`, `oneOf`, `anyOf`, response headers and security requirements
* Compatibility rules for limits, types and enums that are introduced or removed
* References to other files are supported (Java API: `new ApiParser(new FileLoader())`)
* Compatibility rules for `additionalProperties`, exclusive limits, `uniqueItems`, `minProperties`, `maxProperties`, `multipleOf`, `readOnly`, `writeOnly`, `discriminator` and new or removed elements of `allOf`
* Compatibility rules for callbacks, security schemes and the location, `style`, `explode` and `allowEmptyValue` of parameters
* Compatibility rules for `const` and for `items` and `allOf` of asyncapi
* `additionalProperties` and the `items` of asyncapi have the type `Schema` instead of `Object`, a list of `items` is available as `prefixItems`, `Callback` contains path items by their expressions
* Fixed: changes of `additionalProperties`, callbacks and the `items` of asyncapi were ignored
* Fixed: the names of attributes were missing in the YAML output of new and removed elements
* Fixed: `true` and `false` as schema could not be parsed
* Changes of `nullable`, `default`, `deprecated` and `discriminator` of schemas and `explode` of parameters are detected
* The schemas of `allOf`, `anyOf`, `oneOf` and `not` of OpenAPI specifications have the type `jopenapicmp.model.openapi.Schema`
* Fixed: the YAML output did not contain the compatibility changes of list elements and lists that exist in one version only
* Fixed: `NullPointerException` if an enum contains `null`
* Fixed: references with siblings could not be parsed

0.0.5 (2026-12-27)
------------------
* HTML report (option `--html-file`, written by default by the maven plugin)
* Compatibility rules for OpenAPI specifications
* Compatibility rules for minimum, maximum and enum values of schemas
* Fixed: specifications with security requirements of operations could not be parsed
* Fixed: `ClassCastException` for the scopes of OAuth flows and the parameters of links
* Fixed: specifications with lists of types, boolean `exclusiveMinimum`/`exclusiveMaximum`, examples that are not objects or large numbers could not be parsed
* Fixed: decimal places of `minimum`, `maximum` and `multipleOf` were ignored
* Fixed: `security` of the whole OpenAPI specification was ignored
* Changes of boolean attributes are detected
* List elements without a name are compared in their order, servers of OpenAPI specifications by their URL

0.0.4 (2024-12-07)
------------------
* First release
