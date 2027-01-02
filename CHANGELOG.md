# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- `NoJsonSchemaFallbackModule`: `#[JsonSchema]` without `schema` no longer falls back to the `.json` file beside the class and throws `JsonSchemaNotFoundException`. The install order does not matter.
- `StatelessResourceModule` binds `ResourceInterface` to `ResourceClient`, which does not carry the method of `$resource->post` over to the next `uri()`. `$resource->get->uri(...)` still works; `href()` needs the source resource as its third argument. Install it before the module that binds `ResourceInterface`, or `override()` with it.

### Fixed
- The HAL `self` link of a POST, PUT, PATCH or DELETE response has only the query `onGet` reads. It repeated every value the request was sent, a password included. A reverse linker still gets them all, to expand a route such as `/user/{id}`.

## [1.37.1] - 2026-12-16

### Fixed
- `#[JsonSchema]` validates against schemas inside a phar (`phar://` schema directories); it threw `ResourceNotFoundException`.

## [1.37.0] - 2026-11-26

### Added
- A self or new link in a `#link=` fragment can carry a query, `type:rel?query`; it is overlaid on the body to expand the `#[Link]` href and added to the query of the linked request.
- `LinkType::listFromUri()` reads the links of a URI's `#link=` fragment as `uri()` and `newRequest()` do, for a client that follows them itself.

### Changed
- `LinkRelException` names the method a missing rel was looked up in and the rels declared there.

### Fixed
- `href()` reads a `#[Link]` method in any case: `method: 'POST'` no longer throws `ValueError`.

## [1.36.1] - 2026-11-18

### Changed
- No longer conflicts with bear/query-repository 1.20.2 to 1.20.x or bear/async before 0.6.0. bear/query-repository 1.20.2 follows the links of a donut hole embedded with links twice on a cache hit; use 1.20.1 or 1.21 for such a hole.

## [1.36.0] - 2026-11-18

### Added
- `HalLinker::link()` returns a rel's href and title as HAL `_links` has them, and `ResourceLinks` gives a template
  read-only `_link.<rel>.href` / `_link.<rel>.title`.

### Changed
- A request carries its links in its URI as a `#link=type:rel,...` fragment: `toUri()` writes it and `uri()` /
  `newRequest()` read it back. Code that rebuilds a request from `toUri()` must not add the links again.
- Conflicts with bear/async before 0.6.0 and bear/query-repository 1.20.2 to 1.20.x; update them together, e.g.
  `composer update bear/resource bear/query-repository bear/async -W`.
- **Behaviour change**: a request URI with any other fragment throws `UriException`.
- **Behaviour change**: a `#[Link]` href with a fragment throws `LinkHrefException`; remove the fragment.
- **Behaviour change**: `linkSelf()` and `#link=self:<rel>` return the linked resource object, and a following link
  is read from it.
- Requires `ray/aop` 2.20.3 and `ray/di` 2.22.1 or later.
- Implementation classes are marked `@internal`; interfaces, attributes, modules and exceptions stay public.

### Deprecated
- `AppIterator`, `AssistedParam`, `ProviderInterface` and `Exception\HrefNotFoundException` move to
  `src-deprecated/` and still autoload.

### Removed
- The `array $values` first parameter of the `#[Link]`, `#[Embed]` and `#[ResourceParam]` constructors; pass named
  arguments.
- The deprecated `ParameterHandler` and `ParameterHandlerInterface`, which could not be used.

### Fixed
- Psalm 6 reads the `StatusMessageMap` type of `Code::$statusText` again.
- Interfaces and extendable classes carry no purity annotation, so PHPStan reports no purity errors in their
  subclasses and implementations need no `@psalm-capabilities`.
- A `#[Link]` href is reverse-routed with its query: `/blog{?id}` becomes `/blog/1` for a route `/blog/{id}`.

## [1.35.0] - 2026-11-17

### Added
- Psalm purity annotations, including on `RequestInterface::toUri()` / `toUriWithMethod()`,
  `LinkCrawlerInterface::isList()` and `SchemeCollectionInterface::getAdapter()`. Under Psalm 7, a class that implements
  these methods needs a matching `@psalm-capabilities` annotation.
- A class attribute extending `AbstractResourceLayout` declares the resource's layout in its `EMBED` constant: the parts,
  such as a header and a footer, that `onGet()` finds at the top level of the body as `#[Embed]` puts them. A resource
  has one layout, placed through the now public `EmbedInterceptor::embedResource()`. A rel that both the layout and a
  method `#[Embed]` declare throws `ResourceLayoutException`.
- A GET `#[Link]` declared on `onGet()` with the rel `prefetch`, `canonical`, `next`, `prev`, `first` or `last` is also
  output as an RFC 8288 `Link` header of a 200 response, such as `</article/43>; rel="prefetch"` (#377).
  `JsonSchemaLinkHeaderModule` now appends its `describedby` link to an existing `Link` header.

### Changed
- Requires ray/aop 2.19.1 and ray/di 2.19.0 or later.

### Security
- Requires koriym/file-upload 1.0.1 or later, which checks an upload's MIME type against its content
  ([GHSA-9343-66h6-6cjr](https://github.com/koriym/Koriym.FileUpload/security/advisories/GHSA-9343-66h6-6cjr)).

### Fixed
- Module composition no longer fails under `composer dump-autoload --classmap-authoritative`, which broke in 1.34.0 (#380)

### Removed
- The misspelled `JsonSchemalModule`, which has failed to load since `JsonSchemaModule` became final in 1.16.0. Use `JsonSchemaModule`.

## [1.34.2] - 2026-11-13

### Fixed
- A request read once and then changed with `withQuery()`, `addQuery()`, `__invoke()` with a query,
  or `linkSelf()` / `linkNew()` / `linkCrawl()` now executes again on the next read instead of
  returning the stale result (#381, #382)
- `HalRenderer` no longer rewrites the body of the resource it renders: `_embedded` is built for
  the view only, and the body keeps the embedded requests the resource returned. Code that read
  `$ro->body['_embedded']` after rendering should read the view instead (#386)
- An embedded request of a different scheme (an `app://` request in a `page://` body) that has
  already been read is no longer run again when `HalRenderer` renders its parent (#386)
- Serializing a resource no longer runs again an embedded request that has already been read; the
  stored body holds the result the view was rendered from (#386)

## [1.34.1] - 2026-09-11

### Fixed
- Bind `HttpResourceObject` explicitly in `HttpClientModule`; `HttpAdapter::get()`
  resolves it by class, which required just-in-time binding and failed under
  `CompiledInjector` (#379)

## [1.34.0] - 2026-08-29

### Fixed
- `#[Link]` now renders `title` and non-default `method` in HAL links

## [1.33.0] - 2026-06-21

### Added
- `HttpRequestException` for HTTP transport and response parsing failures
- `JsonSchemaException::getErrors()` returning typed `JsonSchemaError` /
  `ConstraintViolation` DTOs through a `JsonSchemaErrors` collection (#364)
- `JsonSchemaRequestException` / `JsonSchemaResponseException` subclasses for
  source discrimination at catch sites (#369)

### Changed
- Set default cURL timeouts for HTTP resource requests: 5 seconds to connect and 30 seconds overall

### Fixed
- Remove invalid Psalm taint-source annotation from `AbstractRequest::__invoke()`

## [1.32.0] - 2026-05-12

### Fixed
- Skip body schema validation for cached rendered responses (#359)
- Allow `HalRenderer` embed evaluation to handle `mixed` return from `jsonSerialize()` (#360)

## [1.31.2] - 2026-05-02

### Fixed
- Support Ray.InputQuery native `array` and `array|null` DTO inputs at the resource parameter boundary

### Changed
- Require `ray/input-query` ^1.1
- Normalize input query `InvalidArgumentException` code `0` to `Code::BAD_REQUEST` when wrapping it as `ParameterException`

## [1.31.1] - 2026-04-29

### Fixed
- Allow `JsonSchemaInterceptor` request validation to flatten Ray.InputQuery `#[Input]` DTO arguments before JSON Schema validation

## [1.31.0] - 2026-02-03

### Added
- `ResourceClient` class — stateless `ResourceInterface` implementation safe for coroutine/async environments
- `Method` enum for type-safe HTTP method parameters
- `ResourceClient::newRequest()` for direct request creation without fluent interface
- `LinkCrawler` extracted from `Linker` for coroutine safety

### Changed
- `Linker` delegates list detection to `LinkCrawler` for shared logic

## [1.30.0] - 2026-01-24

### Added
- `EmbedInterceptorInterface` for swappable embed implementations
  - Allows alternative implementations (e.g., async/parallel embed resolution) to be injected via DI
  - `EmbedInterceptor` now implements this interface
  - `EmbedResourceModule` binds via the interface for extensibility

## [1.29.0] - 2026-01-20

### Added
- Psalm taint annotations for improved security analysis
  - Added `@psalm-taint-specialize` to `AbstractUri::__toString()`
  - Enhanced static analysis for detecting potential security issues

## [1.28.0] - 2024-12-09

### Added
- Ray.InputQuery `#[Input]` attribute support for OPTIONS method
  - OPTIONS requests now properly expand `#[Input]` parameters to show constructor properties
  - Added comprehensive test coverage for Input parameter expansion scenarios

### Fixed
- Bug where non-Input required parameters were dropped when `#[Input]` attribute existed
- OPTIONS method now correctly handles mixed Input and regular parameters

### Changed
- Refactored `OptionsMethodRequest` parameter processing for improved maintainability
  - Extracted Input parameter processing to dedicated method
  - Improved code organization and readability

## [1.27.0] - 2025-11-11

### Changed
- **BREAKING**: Minimum PHP version requirement changed from 8.1 to 8.2
- Migrated from Doctrine Annotations to PHP 8 Attributes
- Upgraded PHPUnit from 9.6 to 11.0
- Migrated PHPUnit XML configuration to latest schema
- Converted PHPUnit annotations to PHP 8 attributes (`@depends` → `#[Depends]`, `@dataProvider` → `#[DataProvider]`)
- Updated Scrutinizer CI to PHP 8.4
- Replaced `nocarrier/hal` with `koriym/hal` ^1.1
- Restored stable Ray dependencies (ray/aop ^2.18.0, ray/di ^2.18.0)
- Applied readonly class optimization by Rector

### Removed
- **BREAKING**: Removed all Doctrine Annotations support
- Removed backward compatibility code for annotations (`getAnnotationParamMetas`, `getAssistedNames`, `addNamedParams`, `getWebContext`, `setAssistedAnnotation`, `getInsFromMethodAnnotations`)
- Removed `doctrine/annotations` dependency
- Removed unnecessary `symfony/polyfill-php83` dependency
- Removed obsolete `@CookieParam` annotation docblocks

**Migration Guide**: Use [bearsunday/rector-bearsunday](https://github.com/bearsunday/rector-bearsunday) to automatically convert annotations to attributes.

### Fixed
- CI workflow to remove PHP 8.1 from test matrix
- Parameter processing to handle methods without attributes correctly
- Updated `.gitignore` for `.phpunit.cache` directory

## [1.26.3] - 2025-07-30

### Changed
- Updated `ray/input-query` dependency to version ^1.0

## [1.26.2] - 2025-07-17

### Changed
- Updated `ray/input-query` dependency to version ^0.3.0

## [1.26.1] - 2025-07-11

### Fixed
- Exception handling in parameter resolution for Ray.InputQuery integration
- Consistent ParameterException throwing when InvalidArgumentException occurs in parameter injection
- Proper exception chaining to preserve debugging context

## [1.26.0] - 2025-07-07

### Added
- Ray.InputQuery integration for file upload handling
- Support for `AbstractFileUpload` return types in `InputFormParam` and `InputFormsParam`
- Ability to pass generated file upload objects directly to resource methods
- Integration tests for file upload functionality
- `InputParam` class for handling input query parameters
- Comprehensive file upload examples and documentation
- Comprehensive type definitions in `Types.php` for improved type safety

### Changed
- Updated `ray/input-query` dependency to version ^0.2.0
- Updated `koriym/file-upload` dependency to version ^0.2.0
- Refactored file upload handling for improved consistency and readability
- Replaced `create` method with `newInstance` for inputQuery instantiation

### Fixed
- Parameter validation to prevent silent errors
- Code style issues in test files

### Dependencies
- `ray/input-query`: ^0.2.0
- `koriym/file-upload`: ^0.2.0
- `ext-fileinfo`: * (required for Windows CI compatibility)

## [1.25.0] - 2024-12-22

### Added
- Request exception handler for JSON schema validation
- Arguments support for `JsonSchemaRequestExceptionHandlerInterface`

### Changed
- Enhanced JSON schema validation error handling

## [1.24.0] - 2024-11-30

### Added
- PHP 8.4 support in CI workflow
- PHPStan baseline configuration

### Changed
- Update `rize/uri-template` requirement from ^0.3 to ^0.4
- Update method parameters to allow nullable types
- Refactor codebase for improved readability and readonly properties
- Replace `assertSame` with `assertJsonStringEqualsJsonString` in tests
- Update copyright year to 2025

## [1.23.0] - 2024-10-01

### Changed
- Make `koriym/json-schema-faker` package optional

## Earlier versions

Please refer to the git history for changes in earlier versions.

[1.31.2]: https://github.com/bearsunday/BEAR.Resource/compare/1.31.1...1.31.2
[1.31.1]: https://github.com/bearsunday/BEAR.Resource/compare/1.31.0...1.31.1
[1.31.0]: https://github.com/bearsunday/BEAR.Resource/compare/1.30.0...1.31.0
[1.30.0]: https://github.com/bearsunday/BEAR.Resource/compare/1.29.0...1.30.0
[1.29.0]: https://github.com/bearsunday/BEAR.Resource/compare/1.28.0...1.29.0
[1.28.0]: https://github.com/bearsunday/BEAR.Resource/compare/1.27.0...1.28.0
[1.27.0]: https://github.com/bearsunday/BEAR.Resource/compare/1.26.3...1.27.0
[1.26.0]: https://github.com/bearsunday/BEAR.Resource/compare/1.25.0...1.26.0
[1.25.0]: https://github.com/bearsunday/BEAR.Resource/compare/1.24.0...1.25.0
[1.24.0]: https://github.com/bearsunday/BEAR.Resource/compare/1.23.0...1.24.0
[1.23.0]: https://github.com/bearsunday/BEAR.Resource/compare/1.22.5...1.23.0
