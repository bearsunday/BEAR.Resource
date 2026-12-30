<?php

declare(strict_types=1);

namespace BEAR\Resource;

use Ray\InputQuery\Attribute\Input;
use Ray\WebContextParam\Annotation\AbstractWebContextParam;
use Ray\WebContextParam\Annotation\QueryParam;
use ReflectionAttribute;
use ReflectionClass;
use ReflectionMethod;
use ReflectionNamedType;
use ReflectionParameter;

use function array_flip;
use function array_intersect_key;
use function array_key_exists;
use function array_keys;
use function array_replace;
use function class_exists;
use function is_array;
use function lcfirst;
use function ltrim;
use function preg_replace;
use function str_replace;
use function str_starts_with;
use function strlen;
use function strtolower;
use function substr;
use function ucwords;

/**
 * Leaves of a query what a method reads
 *
 * @internal
 * @psalm-import-type Query from Types
 */
final readonly class ReadableQuery
{
    /**
     * @param Query $query
     *
     * @return Query
     */
    public function __invoke(ReflectionMethod $method, array $query): array
    {
        $read = [];
        foreach ($method->getParameters() as $parameter) {
            $class = $this->inputClass($parameter);
            $read += $class ? $this->ofInput($class, $query) : array_intersect_key($query, array_flip($this->keys($parameter)));
        }

        // In the order of the query
        return array_replace(array_intersect_key($query, $read), $read);
    }

    /** @return list<string> */
    private function keys(ReflectionParameter $parameter): array
    {
        $webContext = $parameter->getAttributes(AbstractWebContextParam::class, ReflectionAttribute::IS_INSTANCEOF);
        if ($webContext) {
            $param = $webContext[0]->newInstance();

            return $param instanceof QueryParam ? [$param->key] : [];
        }

        // RequiredParam, OptionalParam and ClassParam look for the snake case too
        return [$parameter->name, ltrim(strtolower((string) preg_replace('/[A-Z]/', '_\0', $parameter->name)), '_')];
    }

    /** @return ReflectionClass<object>|null */
    private function inputClass(ReflectionParameter $parameter): ReflectionClass|null
    {
        $type = $parameter->getType();
        if (! $parameter->getAttributes(Input::class) || ! $type instanceof ReflectionNamedType || ! class_exists($type->getName())) {
            return null;
        }

        return new ReflectionClass($type->getName());
    }

    /**
     * @param ReflectionClass<object> $input
     * @param Query                   $query
     *
     * @return Query
     */
    private function ofInput(ReflectionClass $input, array $query): array
    {
        $read = [];
        foreach ($input->getConstructor()?->getParameters() ?? [] as $parameter) {
            if (! $parameter->getAttributes(Input::class)) {
                continue;
            }

            $class = $this->inputClass($parameter);
            $read += $class ? $this->ofNestedInput($parameter->name, $class, $query) : array_intersect_key($query, [$parameter->name => true]);
        }

        return $read;
    }

    /**
     * An input in an input is `address[zip]`, `address_zip` or, without any of them, `zip`
     *
     * @param ReflectionClass<object> $input
     * @param Query                   $query
     *
     * @return Query
     *
     * @see \Ray\InputQuery\InputQuery
     */
    private function ofNestedInput(string $name, ReflectionClass $input, array $query): array
    {
        if (array_key_exists($name, $query) && is_array($query[$name])) {
            /** @var Query $nested */
            $nested = $query[$name];

            return [$name => $this->ofInput($input, $nested)];
        }

        $prefix = $this->camelCase($name);
        $keys = [];
        foreach (array_keys($query) as $key) {
            $camel = $this->camelCase($key);
            if (! str_starts_with($camel, $prefix) || $camel === $prefix) {
                continue;
            }

            $keys[lcfirst(substr($camel, strlen($prefix)))] = $key;
        }

        if ($keys === []) {
            return $this->ofInput($input, $query);
        }

        $nested = [];
        foreach ($keys as $nestedKey => $key) {
            /** @psalm-suppress MixedAssignment */
            $nested[$nestedKey] = $query[$key];
        }

        $read = [];
        /** @psalm-suppress MixedAssignment */
        foreach ($this->ofInput($input, $nested) as $nestedKey => $value) {
            $read[$keys[$nestedKey]] = $value;
        }

        return $read;
    }

    private function camelCase(string $key): string
    {
        return lcfirst(str_replace(' ', '', ucwords(str_replace(['-', '_'], ' ', strtolower($key)))));
    }
}
