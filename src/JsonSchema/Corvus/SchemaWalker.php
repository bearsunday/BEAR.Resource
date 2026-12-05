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
        private SchemaDocuments $documents,
        private SchemaPath $paths,
        private JsonPointer $jsonPointer,
        private SchemaKeywords $keywords,
    ) {
    }

    /**
     * Root of a schema file, based on its own `$id`.
     *
     * @return CorvusSchemaNode
     */
    public function root(string $path): array
    {
        $document = $this->documents->load($path);

        return ['file' => $path, 'base' => $this->rebase($path, $document, $path), 'node' => $document];
    }

    /**
     * File a result row's schema location is relative to, found by walking its
     * evaluation location (e.g. `/properties/name/$ref/required`) from the root
     * document. Null when the walk cannot tell: a base URI that is not a file, or a
     * dynamic reference whose target depends on the documents in the dynamic scope.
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
        while ($at['node'] instanceof stdClass && (! $owns($at['node']) || $this->documents->ignoresRefSiblings($at['file']))) {
            $ref = $at['node']->{'$ref'} ?? null;
            $key = (string) $at['base'] . '#' . (string) $ref;
            if (! is_string($ref) || isset($visited[$key])) {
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
     * @return CorvusSchemaNode
     */
    public function enter(array $at, string $segment): array
    {
        $node = $this->jsonPointer->valueAt($at['node'], '/' . $this->jsonPointer->escape($segment));

        return ['file' => $at['file'], 'base' => $this->rebase($at['base'], $node, $at['file']), 'node' => $node];
    }

    /**
     * Base URI inside a node: its `$id` (`id` in draft-04) resolved against the outer
     * base. Null once it leaves the file system.
     */
    private function rebase(string|null $base, mixed $node, string $file): string|null
    {
        if ($base === null || ! $node instanceof stdClass) {
            return $base;
        }

        $id = $node->{$this->documents->idKeyword($file)} ?? null;
        if (! is_string($id)) {
            return $base;
        }

        [$uri] = explode('#', $id, 2);

        return $uri === '' ? $base : $this->paths->resolve($base, $uri);
    }

    /**
     * Target of a `$ref` found at `$at`: a resource embedded with `$id` in the same
     * file, or another file; then a JSON pointer or an anchor inside it.
     *
     * @param CorvusSchemaNode $at
     *
     * @return CorvusSchemaNode|null null when the base or the target is not a file
     */
    private function follow(array $at, string $ref): array|null
    {
        if ($at['base'] === null) {
            return null;
        }

        [$uri, $fragment] = explode('#', $ref, 2) + [1 => ''];
        $target = $uri === '' ? $at['base'] : $this->paths->resolve($at['base'], $uri);
        if ($target === null) {
            return null;
        }

        $resource = $this->find($this->root($at['file']), static fn (array $candidate): bool => $candidate['base'] === $target);
        if ($resource === null && $this->documents->stamp($target) !== null) {
            $resource = $this->root($target);
        }

        return $resource === null ? null : $this->fragment($resource, rawurldecode($fragment));
    }

    /**
     * @param CorvusSchemaNode $resource
     *
     * @return CorvusSchemaNode|null
     */
    private function fragment(array $resource, string $fragment): array|null
    {
        if ($fragment === '' || str_starts_with($fragment, '/')) {
            $at = $resource;
            foreach ($this->jsonPointer->segments($fragment) as $segment) {
                $at = $this->enter($at, $segment);
            }

            return $at;
        }

        $idKeyword = $this->documents->idKeyword($resource['file']);

        return $this->find($resource, static function (array $candidate) use ($fragment, $idKeyword): bool {
            $node = $candidate['node'];

            return $node instanceof stdClass
                && (($node->{'$anchor'} ?? null) === $fragment || ($node->{'$dynamicAnchor'} ?? null) === $fragment || ($node->{$idKeyword} ?? null) === '#' . $fragment);
        });
    }

    /**
     * @param CorvusSchemaNode                 $at
     * @param callable(CorvusSchemaNode): bool $matches
     *
     * @return CorvusSchemaNode|null
     */
    private function find(array $at, callable $matches): array|null
    {
        if (! $at['node'] instanceof stdClass) {
            return null;
        }

        if ($matches($at)) {
            return $at;
        }

        foreach ($this->keywords->subschemas($at['node']) as $child) {
            $found = $this->find(['file' => $at['file'], 'base' => $this->rebase($at['base'], $child, $at['file']), 'node' => $child], $matches);
            if ($found !== null) {
                return $found;
            }
        }

        return null;
    }
}
