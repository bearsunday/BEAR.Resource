<?php

declare(strict_types=1);

namespace BEAR\Resource\JsonSchema\Corvus;

use BEAR\Resource\Types;
use stdClass;

use function explode;
use function is_string;
use function str_starts_with;
use function substr;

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

    /** @var array<string, array<string, CorvusSchemaNode>> */
    private array $indexes = [];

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
     * @return CorvusSchemaNode
     */
    public function child(array $parent, mixed $node): array
    {
        return ['file' => $parent['file'], 'base' => $this->rebase($parent['base'], $node, $parent['file']), 'node' => $node];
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

        $embedded = $this->index($file)[$target] ?? null;
        if ($embedded !== null) {
            return $embedded;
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
     * @return array<string, CorvusSchemaNode>
     */
    private function index(string $file): array
    {
        $stamp = $this->documents->stamp($file);
        if (! isset($this->indexes[$file]) || $this->indexStamps[$file] !== $stamp) {
            $this->indexes[$file] = [];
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
            $this->indexes[$file][$base] ??= $at;
            foreach ($this->anchors($node, $file) as $anchor) {
                $this->indexes[$file][$base . '#' . $anchor] ??= $at;
            }
        }

        foreach ($this->keywords->subschemas($node) as $child) {
            $this->collect($this->child($at, $child));
        }
    }

    /** @return list<string> */
    private function anchors(stdClass $node, string $file): array
    {
        $anchors = [];
        foreach (['$anchor', '$dynamicAnchor'] as $keyword) {
            $name = $node->{$keyword} ?? null;
            if (! is_string($name)) {
                continue;
            }

            $anchors[] = $name;
        }

        $id = $node->{$this->idKeywords[$file]} ?? null;
        if (is_string($id) && str_starts_with($id, '#')) {
            $anchors[] = substr($id, 1);
        }

        return $anchors;
    }
}
