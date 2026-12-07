<?php

declare(strict_types=1);

namespace BEAR\Resource\JsonSchema\Corvus;

use BEAR\Resource\Types;
use stdClass;

use function array_key_exists;
use function explode;
use function is_string;
use function property_exists;

/**
 * Base URIs of schema nodes, and the resources and anchors they name in each file.
 *
 * @internal
 * @psalm-import-type CorvusSchemaNode from Types
 * @psalm-suppress MixedAssignment Schema nodes are decoded JSON; shapes are checked at the use sites.
 */
final class SchemaResources
{
    /** @var array<string, string> */
    private array $idKeywords = [];

    /** @var array<string, bool> */
    private array $siblingsIgnored = [];

    /** @var array<string, string|null> */
    private array $indexStamps = [];

    /** @var array<string, array<string, CorvusSchemaNode|null>> null: a name whose target cannot be told */
    private array $indexes = [];

    /** @var array<string, array<string, string>> keyword that declared each anchor */
    private array $anchorKeywords = [];

    public function __construct(
        private SchemaDocuments $documents,
        private SchemaPath $paths,
        private SchemaKeywords $keywords,
    ) {
    }

    /**
     * Root of a schema file, based on its own `$id`. Nodes of a file must be reached
     * from its root.
     *
     * @return CorvusSchemaNode
     */
    public function root(string $path): array
    {
        $document = $this->documents->load($path);
        $this->idKeywords[$path] = $this->documents->idKeyword($document);
        $this->siblingsIgnored[$path] = $this->documents->ignoresRefSiblings($document);

        return ['file' => $path, 'base' => $this->rebase($path, $document, $path), 'node' => $document];
    }

    /**
     * @param CorvusSchemaNode $parent
     *
     * @return CorvusSchemaNode|null null for an embedded resource with its own `$schema`
     */
    public function child(array $parent, mixed $node): array|null
    {
        if ($this->switchesDialect($node, $parent['file'])) {
            return null;
        }

        return ['file' => $parent['file'], 'base' => $this->rebase($parent['base'], $node, $parent['file']), 'node' => $node];
    }

    /** @psalm-assert-if-true stdClass $node */
    public function declaresId(mixed $node): bool
    {
        return $node instanceof stdClass && (is_string($node->{'$id'} ?? null) || is_string($node->id ?? null));
    }

    public function ignoresRefSiblings(string $file): bool
    {
        return $this->siblingsIgnored[$file];
    }

    /**
     * Resource a `$ref` in `$file` names by its absolute `$target`: one embedded with
     * `$id` in the same file, or another file.
     *
     * @return CorvusSchemaNode|null
     */
    public function resource(string $file, string $target): array|null
    {
        $root = $this->root($file);
        if ($root['base'] === $target) {
            return $root;
        }

        $index = $this->index($file);
        if (array_key_exists($target, $index)) {
            return $index[$target];
        }

        return $this->paths->of($target) !== null && $this->documents->stamp($target) !== null ? $this->root($target) : null;
    }

    /**
     * @param CorvusSchemaNode $resource
     *
     * @return CorvusSchemaNode|null
     */
    public function anchor(array $resource, string $name): array|null
    {
        return $resource['base'] === null ? null : $this->index($resource['file'])[$resource['base'] . '#' . $name] ?? null;
    }

    /**
     * Base URI inside a node: its `$id` (`id` in draft-04) resolved against the outer
     * base. A dialect that ignores `$ref` siblings ignores the `$id` beside it too.
     * Null once a relative `$id` meets a base that is not a file path.
     */
    private function rebase(string|null $base, mixed $node, string $file): string|null
    {
        if (! $node instanceof stdClass) {
            return $base;
        }

        $id = $node->{$this->idKeywords[$file]} ?? null;
        if (! is_string($id) || ($this->siblingsIgnored[$file] && is_string($node->{'$ref'} ?? null))) {
            return $base;
        }

        [$uri] = explode('#', $id, 2);

        return $uri === '' ? $base : $this->paths->resolve($base, $uri);
    }

    /**
     * Nodes of a file by base URI (the resource roots) and by base URI and anchor.
     *
     * @return array<string, CorvusSchemaNode|null>
     */
    private function index(string $file): array
    {
        $stamp = $this->documents->stamp($file);
        if (! isset($this->indexes[$file]) || $this->indexStamps[$file] !== $stamp) {
            $this->indexes[$file] = [];
            $this->anchorKeywords[$file] = [];
            $this->collect($this->root($file));
            $this->indexStamps[$file] = $stamp;
        }

        return $this->indexes[$file];
    }

    /** @param CorvusSchemaNode $at */
    private function collect(array $at): void
    {
        [$file, $base, $node] = [$at['file'], $at['base'], $at['node']];
        if (! $node instanceof stdClass) {
            return;
        }

        if ($base !== null) {
            $this->register($file, $base, $at);
            foreach ($this->keywords->anchors($node, $this->idKeywords[$file], $this->siblingsIgnored[$file]) as $keyword => $anchor) {
                $this->registerAnchor($file, $base . '#' . $anchor, $keyword, $at);
            }
        }

        foreach ($this->keywords->subschemas($node) as $child) {
            $entered = $this->child($at, $child);
            if ($entered === null) {
                $this->forget($file, $base, $child);
                continue;
            }

            $this->collect($entered);
        }
    }

    /**
     * Corvus resolves a base URI named twice to the first resource.
     *
     * @param CorvusSchemaNode|null $at
     */
    private function register(string $file, string|null $base, array|null $at): void
    {
        if ($base === null || array_key_exists($base, $this->indexes[$file])) {
            return;
        }

        $this->indexes[$file][$base] = $at;
    }

    /**
     * Corvus resolves an anchor named twice by one keyword to the first node. Named by
     * different keywords, it follows dialect rules this index does not, so it is left
     * unknown.
     *
     * @param CorvusSchemaNode $at
     */
    private function registerAnchor(string $file, string $key, string $keyword, array $at): void
    {
        $known = $this->anchorKeywords[$file][$key] ?? null;
        if ($known === null) {
            $this->indexes[$file][$key] = $at;
            $this->anchorKeywords[$file][$key] = $keyword;

            return;
        }

        if ($known === $keyword || ($this->indexes[$file][$key]['node'] ?? null) === $at['node']) {
            return;
        }

        $this->indexes[$file][$key] = null;
    }

    /**
     * Corvus compiles an embedded resource declaring both an id and a `$schema` in
     * that dialect. Only a dialect that resolves differently is left to Corvus.
     */
    private function switchesDialect(mixed $node, string $file): bool
    {
        if (! $this->declaresId($node) || ! property_exists($node, '$schema')) {
            return false;
        }

        return $this->documents->idKeyword($node) !== $this->idKeywords[$file]
            || $this->documents->ignoresRefSiblings($node) !== $this->siblingsIgnored[$file];
    }

    /** Marks the resources in a subtree the walker does not follow as unknown. */
    private function forget(string $file, string|null $base, mixed $node): void
    {
        if (! $node instanceof stdClass) {
            return;
        }

        foreach ($this->embeddedBases($base, $node) as $embedded) {
            $this->register($file, $embedded, null);
            foreach ($this->keywords->subschemas($node) as $child) {
                $this->forget($file, $embedded, $child);
            }
        }
    }

    /**
     * Bases a node may start under either id keyword, as the dialect deciding which
     * one counts is not followed.
     *
     * @return array<string, string|null>
     */
    private function embeddedBases(string|null $base, stdClass $node): array
    {
        $bases = [];
        foreach (['$id', 'id'] as $keyword) {
            $id = $node->{$keyword} ?? null;
            if (! is_string($id)) {
                continue;
            }

            [$uri] = explode('#', $id, 2);
            $embedded = $uri === '' ? $base : $this->paths->resolve($base, $uri);
            $bases[(string) $embedded] = $embedded;
        }

        return $bases === [] ? [(string) $base => $base] : $bases;
    }
}
