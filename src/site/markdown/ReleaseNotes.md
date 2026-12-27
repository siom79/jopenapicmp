Versions
========

The following versions of jopenapicmp are available:

0.0.5 (unreleased)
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
