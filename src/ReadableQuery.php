<?php

declare(strict_types=1);

namespace BEAR\Resource;

use ArrayObject;
use BEAR\Resource\Annotation\ResourceParam;
use Ray\InputQuery\Attribute\Input;
use Ray\WebContextParam\Annotation\AbstractWebContextParam;
use Ray\WebContextParam\Annotation\QueryParam;
use ReflectionAttribute;
use ReflectionClass;
use ReflectionMethod;
use ReflectionNamedType;
use ReflectionParameter;

use function array_filter;
use function array_flip;
use function array_intersect_key;
use function array_key_exists;
use function array_keys;
use function array_map;
use function array_replace;
use function array_replace_recursive;
use function class_exists;
use function explode;
use function implode;
use function is_a;
use function is_array;
use function is_string;
use function lcfirst;
use function ltrim;
use function preg_match_all;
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
            $resourceParam = $this->resourceParam($method, $parameter);
            $class = $resourceParam ? null : $this->inputClass($parameter);
            $keys = $resourceParam ? $this->templateKeys($resourceParam) : $this->keys($parameter);
            $read = $this->merge($read, $class ? $this->ofInput($class, $query) : array_intersect_key($query, array_flip($keys)));
        }

        // In the order of the query
        return array_replace(array_intersect_key($query, $read), $read);
    }

    /** @see NamedParamMetas One on the method comes before one on the parameter */
    private function resourceParam(ReflectionMethod $method, ReflectionParameter $parameter): ResourceParam|null
    {
        foreach ($method->getAttributes(ResourceParam::class) as $attribute) {
            $resourceParam = $attribute->newInstance();
            if ($resourceParam->param === $parameter->name) {
                return $resourceParam;
            }
        }

        $attributes = $parameter->getAttributes(ResourceParam::class);

        return $attributes ? $attributes[0]->newInstance() : null;
    }

    /**
     * The variables of the URI template: `app://self/user{?id,name}` reads `id` and `name`
     *
     * @return list<string>
     */
    private function templateKeys(ResourceParam $resourceParam): array
    {
        if (! $resourceParam->templated) {
            return [];
        }

        preg_match_all('/\{[+#.\/;?&]?([^}]+)}/', $resourceParam->uri, $matches);

        return explode(',', (string) preg_replace('/\*|:\d+/', '', implode(',', $matches[1])));
    }

    /** @return list<string> */
    private function keys(ReflectionParameter $parameter): array
    {
        $webContext = $parameter->getAttributes(AbstractWebContextParam::class, ReflectionAttribute::IS_INSTANCEOF);
        if ($webContext) {
            $param = $webContext[0]->newInstance();

            return $param instanceof QueryParam ? [$param->key] : [];
        }

        if ($parameter->getAttributes(Input::class)) {
            return [$parameter->name];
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
            $attributes = $parameter->getAttributes(Input::class);
            if (! $attributes) {
                continue;
            }

            $name = $parameter->name;
            $class = $this->inputClass($parameter);
            $item = $attributes[0]->newInstance()->item;
            $read = $this->merge($read, match (true) {
                $item !== null && class_exists($item) && $this->hasItems($parameter) => $this->ofItems($name, new ReflectionClass($item), $query),
                $class !== null => $this->ofNestedInput($name, $class, $query),
                default => array_intersect_key($query, [$name => true]),
            });
        }

        return $read;
    }

    /** InputQuery makes the items of an array and an ArrayObject only. A value of another type is read as it is. */
    private function hasItems(ReflectionParameter $parameter): bool
    {
        $type = $parameter->getType();

        return $type instanceof ReflectionNamedType && ($type->getName() === 'array' || is_a($type->getName(), ArrayObject::class, true));
    }

    /**
     * `#[Input(item: UserInput::class)] array $users` is `users[0][name]`
     *
     * @param ReflectionClass<object> $item
     * @param Query                   $query
     *
     * @return Query
     */
    private function ofItems(string $name, ReflectionClass $item, array $query): array
    {
        $value = $query[$name] ?? null;
        if (! is_array($value)) {
            return [];
        }

        /** @var array<Query> $items */
        $items = array_filter($value, is_array(...));

        return [$name => array_map(fn (array $itemQuery): array => $this->ofInput($item, $itemQuery), $items)];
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
        // A query such as `?0=x` has an integer key
        foreach (array_filter(array_keys($query), is_string(...)) as $key) {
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

    /**
     * Two inputs can read different properties of the same array
     *
     * @param Query $read
     * @param Query $more
     *
     * @return Query
     */
    private function merge(array $read, array $more): array
    {
        return array_replace_recursive($read, $more); // @phpstan-ignore return.type (the keys are those of the two)
    }

    private function camelCase(string $key): string
    {
        return lcfirst(str_replace(' ', '', ucwords(str_replace(['-', '_'], ' ', strtolower($key)))));
    }
}
