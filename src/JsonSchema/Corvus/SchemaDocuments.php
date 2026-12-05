<?php

declare(strict_types=1);

namespace BEAR\Resource\JsonSchema\Corvus;

use BEAR\Resource\Exception\UnsupportedSchemaException;
use stdClass;

use function clearstatcache;
use function file_get_contents;
use function filemtime;
use function filesize;
use function is_bool;
use function is_file;
use function is_string;
use function json_decode;
use function preg_match;
use function preg_replace;
use function sprintf;
use function str_starts_with;

use const JSON_THROW_ON_ERROR;

/**
 * Loads schema files (cached per path, mtime and size) and tells their dialect.
 *
 * @internal
 * @psalm-suppress MixedAssignment, MixedArgument, PossiblyNullArgument Schema nodes are decoded JSON; shapes are checked at the use sites.
 */
final class SchemaDocuments
{
    private const DRAFT04 = 'http://json-schema.org/draft-04/schema';
    private const REF_SIBLINGS_HONOURED = '~^https://json-schema\.org/draft/(2019-09|2020-12)/schema#?\z~';

    /** @var array<string, array{string, mixed}> */
    private array $documents = [];

    public function __construct(
        private Draft04BoundDetector $draft04,
        private SchemaPath $paths,
    ) {
    }

    /** Corvus resolver callback: absolute `file://` URI to decoded document, or null. */
    public function resolve(string $uri): stdClass|bool|null
    {
        $path = $this->paths->of($uri);
        if ($path === null) {
            return null;
        }

        $document = $this->load($path);

        return $document instanceof stdClass || is_bool($document) ? $document : null;
    }

    public function load(string $path): mixed
    {
        $stamp = $this->stamp($path);
        if ($stamp === null) {
            return null;
        }

        $cached = $this->documents[$path] ?? null;
        if ($cached !== null && $cached[0] === $stamp) {
            return $cached[1];
        }

        /** @psalm-suppress MixedAssignment */
        $document = json_decode((string) file_get_contents($path), false, 512, JSON_THROW_ON_ERROR);
        if ($document instanceof stdClass) {
            $this->normalizeDialect($document, $path);
        }

        $this->documents[$path] = [$stamp, $document];

        return $document;
    }

    /** Change marker of a file (mtime and size); null when it is not a file. */
    public function stamp(string $path): string|null
    {
        clearstatcache(true, $path);

        return is_file($path) ? sprintf('%d:%d', (int) filemtime($path), (int) filesize($path)) : null;
    }

    /**
     * Corvus reads `$schema` at the document root only and does not recognise the
     * `https://` spelling of the draft-04/06/07 ids (it would fall back to 2020-12),
     * so rewrite it. Documents without `$schema` are compiled as draft-07, which does
     * not know draft-04's boolean `exclusiveMinimum`/`exclusiveMaximum`; fail instead
     * of silently ignoring them.
     */
    private function normalizeDialect(stdClass $document, string $path): void
    {
        $declared = $document->{'$schema'} ?? null;
        if (is_string($declared)) {
            $document->{'$schema'} = preg_replace('#^https://(json-schema\.org/draft-0[467]/schema)#', 'http://$1', $declared);

            return;
        }

        if ($this->draft04->usesBooleanBound($document)) {
            throw new UnsupportedSchemaException(sprintf('%s uses draft-04 boolean exclusiveMinimum/exclusiveMaximum without "$schema". Declare "$schema": "http://json-schema.org/draft-04/schema#".', $path));
        }
    }

    /**
     * Every dialect but 2019-09 and 2020-12: Corvus compiles a document without
     * `$schema`, or with one it does not know, as draft-07.
     */
    public function ignoresRefSiblings(mixed $document): bool
    {
        return preg_match(self::REF_SIBLINGS_HONOURED, (string) $this->declaredDialect($document)) !== 1;
    }

    /** The keyword naming a schema resource in the document's dialect. */
    public function idKeyword(mixed $document): string
    {
        return str_starts_with((string) $this->declaredDialect($document), self::DRAFT04) ? 'id' : '$id';
    }

    private function declaredDialect(mixed $document): string|null
    {
        $declared = $document instanceof stdClass ? $document->{'$schema'} ?? null : null;

        return is_string($declared) ? $declared : null;
    }
}
