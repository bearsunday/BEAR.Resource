<?php

declare(strict_types=1);

namespace BEAR\Resource\JsonSchema\Corvus;

use function array_pop;
use function explode;
use function implode;
use function preg_match;
use function rawurldecode;
use function str_starts_with;
use function strrpos;
use function substr;

/**
 * Filesystem paths of schema documents.
 *
 * @internal
 */
final class SchemaPath
{
    /** Absolute path of a `file://` URI or absolute path (fragment stripped); null for other schemes. */
    public function of(string $uri): string|null
    {
        [$uri] = explode('#', $uri, 2);
        if (str_starts_with($uri, 'file://')) {
            return rawurldecode(substr($uri, 7));
        }

        return str_starts_with($uri, '/') ? $uri : null;
    }

    /**
     * Absolute path, or absolute URI of another scheme, that a reference (without
     * fragment) points to from `$base`. Null when a relative reference meets a base
     * that is not a file path.
     */
    public function resolve(string|null $base, string $ref): string|null
    {
        $path = $this->of($ref);
        if ($path !== null) {
            return $path;
        }

        if (preg_match('#^[a-z][a-z0-9+.-]*:#i', $ref) === 1) {
            return $ref;
        }

        if ($base === null || $this->of($base) === null) {
            return null;
        }

        $parts = explode('/', substr($base, 0, (int) strrpos($base, '/')) . '/' . $ref);
        $resolved = [];
        foreach ($parts as $part) {
            if ($part === '..') {
                array_pop($resolved);
            } elseif ($part !== '.') {
                $resolved[] = $part;
            }
        }

        return implode('/', $resolved);
    }
}
