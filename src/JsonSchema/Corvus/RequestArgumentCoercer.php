<?php

declare(strict_types=1);

namespace BEAR\Resource\JsonSchema\Corvus;

use stdClass;

use function in_array;
use function is_array;
use function is_finite;
use function is_float;
use function is_int;
use function is_numeric;
use function is_string;
use function preg_match;
use function property_exists;
use function trim;

/**
 * Turns string request arguments into the scalar type the schema declares for them.
 *
 * Scope is deliberately small: top-level properties only, string input only, and
 * only when the declared type does not accept a string. Arguments the resource
 * method type-hints (`int $id`) are already typed when the interceptor runs; this
 * covers untyped / `string` / `mixed` parameters that a schema types as
 * integer, number or boolean. Nested values are left untouched. `$ref` chains on
 * the root and on a property are followed until a schema declares the property
 * or its `type`.
 *
 * Casting is strict: boolean accepts only `true` / `false`, integer only digits with
 * an optional minus, number only a numeric string without surrounding whitespace.
 * A value that does not fit (integer overflow, infinite number) stays a string,
 * so validation reports it as a type error.
 *
 * @internal
 * @psalm-suppress MixedAssignment, MixedArgument, PossiblyNullArgument Schema nodes are decoded JSON; shapes are checked at the use sites.
 */
final class RequestArgumentCoercer
{
    public function __construct(private SchemaWalker $walker)
    {
    }

    /**
     * @param array<array-key, mixed> $arguments
     *
     * @return array<array-key, mixed>
     */
    public function coerce(array $arguments, string $schemaPath): array
    {
        $root = $this->walker->root($schemaPath);
        /** @psalm-suppress MixedAssignment */
        foreach ($arguments as $name => $value) {
            if (! is_string($value)) {
                continue;
            }

            $name = (string) $name;
            $owner = $this->walker->owner($root, static fn (stdClass $node): bool => ($node->properties ?? null) instanceof stdClass && property_exists($node->properties, $name));
            if ($owner === null) {
                continue;
            }

            $properties = $this->walker->enter($owner, 'properties');
            $property = $properties === null ? null : $this->walker->enter($properties, $name);
            $typed = $property === null ? null : $this->walker->owner($property, static fn (stdClass $node): bool => property_exists($node, 'type'));
            if ($typed === null || ! $typed['node'] instanceof stdClass) {
                continue;
            }

            $arguments[$name] = $this->cast($value, $typed['node']->type);
        }

        return $arguments;
    }

    private function cast(string $value, mixed $type): mixed
    {
        $types = is_array($type) ? $type : [$type];
        if (in_array('string', $types, true)) {
            return $value;
        }

        return $this->integer($value, $types) ?? $this->number($value, $types) ?? $this->boolean($value, $types) ?? $value;
    }

    /** @param array<mixed> $types */
    private function integer(string $value, array $types): int|null
    {
        if (! in_array('integer', $types, true) || preg_match('/^-?\d+\z/', $value) !== 1 || ! is_numeric($value)) {
            return null;
        }

        $number = $this->numeric($value);

        return is_int($number) ? $number : null;
    }

    /** @param array<mixed> $types */
    private function number(string $value, array $types): int|float|null
    {
        if (! in_array('number', $types, true) || ! is_numeric($value) || trim($value) !== $value) {
            return null;
        }

        $number = $this->numeric($value);

        return is_float($number) && ! is_finite($number) ? null : $number;
    }

    /**
     * The value as PHP reads a numeric literal: int, or float when it does not fit.
     *
     * @param numeric-string $value
     */
    private function numeric(string $value): int|float
    {
        /** @psalm-suppress InvalidOperand */
        return 0 + $value;
    }

    /** @param array<mixed> $types */
    private function boolean(string $value, array $types): bool|null
    {
        return in_array('boolean', $types, true) && in_array($value, ['true', 'false'], true) ? $value === 'true' : null;
    }
}
