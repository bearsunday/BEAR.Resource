<?php

declare(strict_types=1);

namespace BEAR\Resource\JsonSchema\Corvus;

use BEAR\Resource\Types;
use stdClass;

use function count;
use function explode;
use function in_array;
use function is_string;
use function property_exists;
use function rawurldecode;
use function str_starts_with;

/**
 * Walks schema nodes across files, tracking the base URI their `$ref`s resolve against.
 *
 * @internal
 * @psalm-import-type CorvusSchemaNode from Types
 * @psalm-suppress MixedAssignment Schema nodes are decoded JSON; shapes are checked at the use sites.
 */
final class SchemaWalker
{
    private const REFERENCES = ['$ref', '$dynamicRef', '$recursiveRef'];

    public function __construct(
        private SchemaResources $resources,
        private SchemaPath $paths,
        private SchemaKeywords $keywords,
        private JsonPointer $jsonPointer,
    ) {
    }

    /**
     * Root of a schema file, based on its own `$id`.
     *
     * @return CorvusSchemaNode
     */
    public function root(string $path): array
    {
        return $this->resources->root($path);
    }

    /**
     * File a result row's schema location is relative to, found by walking its
     * evaluation location (e.g. `/properties/name/$ref/required`) from the root
     * document. Null when the walk cannot tell: a relative reference under a base
     * that is not a file path, a dynamic reference whose target depends on the
     * documents in the dynamic scope, an embedded resource with its own `$schema`,
     * an anchor named by two keywords, or a pointer through data that declares an id.
     */
    public function documentOf(string $rootPath, string $evaluationLocation): string|null
    {
        $at = $this->root($rootPath);
        $files = [$rootPath => true];
        foreach ($this->jsonPointer->segments($evaluationLocation) as $segment) {
            $at = $this->step($at, $segment, count($files) > 1);
            if ($at === null) {
                return null;
            }

            $files[$at['file']] = true;
        }

        return $at['file'];
    }

    /**
     * @param CorvusSchemaNode $at
     *
     * @return CorvusSchemaNode|null
     */
    private function step(array $at, string $segment, bool $crossedFiles): array|null
    {
        if (! in_array($segment, self::REFERENCES, true)) {
            $owner = $at['node'] instanceof stdClass ? $this->owner($at, static fn (stdClass $node): bool => property_exists($node, $segment)) : $at;

            return $owner === null ? null : $this->enter($owner, $segment);
        }

        $ref = $at['node'] instanceof stdClass ? $at['node']->{$segment} ?? null : null;
        if (! is_string($ref)) {
            return $this->enter($at, $segment);
        }

        if ($segment !== '$ref' && ($crossedFiles || ! str_starts_with($ref, '#'))) {
            return null;
        }

        return $this->follow($at, $ref);
    }

    /**
     * Follows `$ref`s from a node until one owns what `$owns` asks for. Corvus leaves
     * such hops out of the evaluation location when the `$ref` is the only thing
     * evaluated: the node has nothing else, or the dialect (draft-07 and earlier)
     * ignores the siblings.
     *
     * @param CorvusSchemaNode         $at
     * @param callable(stdClass): bool $owns
     *
     * @return CorvusSchemaNode|null null when no node on the chain owns it
     */
    public function owner(array $at, callable $owns): array|null
    {
        $visited = [];
        while ($at['node'] instanceof stdClass && (! $owns($at['node']) || $this->resources->ignoresRefSiblings($at['file']))) {
            $ref = $at['node']->{'$ref'} ?? null;
            if (! is_string($ref)) {
                break;
            }

            $key = (string) $at['base'] . '#' . $ref;
            if (isset($visited[$key])) {
                break;
            }

            $visited[$key] = true;
            $at = $this->follow($at, $ref);
            if ($at === null) {
                return null;
            }
        }

        return $at['node'] instanceof stdClass && $owns($at['node']) ? $at : null;
    }

    /**
     * @param CorvusSchemaNode $at
     *
     * @return CorvusSchemaNode|null null for an embedded resource with its own `$schema`
     */
    public function enter(array $at, string $segment): array|null
    {
        return $this->resources->child($at, $this->jsonPointer->valueAt($at['node'], '/' . $this->jsonPointer->escape($segment)));
    }

    /**
     * Target of a `$ref` found at `$at`: a resource embedded with `$id` in the same
     * file, or another file; then a JSON pointer or an anchor inside it.
     *
     * @param CorvusSchemaNode $at
     *
     * @return CorvusSchemaNode|null
     */
    private function follow(array $at, string $ref): array|null
    {
        [$uri, $fragment] = explode('#', $ref, 2) + [1 => ''];
        $target = $uri === '' ? $at['base'] : $this->paths->resolve($at['base'], $uri);
        if ($target === null) {
            return null;
        }

        $resource = $this->resources->resource($at['file'], $target);

        return $resource === null ? null : $this->fragment($resource, rawurldecode($fragment));
    }

    /**
     * @param CorvusSchemaNode $resource
     *
     * @return CorvusSchemaNode|null
     */
    private function fragment(array $resource, string $fragment): array|null
    {
        if ($fragment !== '' && ! str_starts_with($fragment, '/')) {
            return $this->resources->anchor($resource, $fragment);
        }

        $at = $resource;
        $walked = [];
        foreach ($this->jsonPointer->segments($fragment) as $segment) {
            $walked[] = $segment;
            $at = $this->enter($at, $segment);
            if ($at === null || (! $this->keywords->isSubschemaAt($walked) && $this->resources->declaresId($at['node']))) {
                return null;
            }
        }

        return $at;
    }
}
