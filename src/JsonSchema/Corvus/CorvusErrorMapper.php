<?php

declare(strict_types=1);

namespace BEAR\Resource\JsonSchema\Corvus;

use BEAR\Resource\Types;
use stdClass;

use function array_filter;
use function get_object_vars;
use function in_array;
use function is_array;
use function property_exists;

/**
 * Converts Corvus `Detailed` result rows into justinrainbow-shaped error rows.
 *
 * Corvus reports no parameters, so they are recovered from the schema node the
 * row's schema location points at and from the data.
 *
 * @internal
 * @psalm-import-type CorvusResultRow from Types
 * @psalm-import-type JsonSchemaValidatorErrors from Types
 * @psalm-suppress MixedAssignment, RawObjectIteration Schema nodes and data are decoded JSON; shapes are checked at the use sites.
 */
final class CorvusErrorMapper
{
    /** Reported by Corvus at the missing property, by justinrainbow at the object. */
    private const DEPENDENCIES = ['dependencies', 'dependentRequired'];

    public function __construct(
        private SchemaDocuments $documents,
        private SchemaWalker $walker,
        private ResultLeaves $leaves,
        private ConstraintParams $params,
        private ErrorRow $errorRow,
        private JsonPointer $jsonPointer,
        private SchemaKeywords $keywords,
    ) {
    }

    /**
     * @param list<CorvusResultRow> $rows
     *
     * @return JsonSchemaValidatorErrors
     */
    public function map(array $rows, string $schemaPath, mixed $data): array
    {
        $errors = [];
        foreach ($this->leaves->of($rows) as $row) {
            $errors[] = $this->toError($row, $schemaPath, $data);
        }

        if ($errors === []) {
            // The instance is invalid but no leaf survived (e.g. a boolean `false` schema).
            return [$this->errorRow->build('', 'unknown', [])];
        }

        // justinrainbow lists missing properties before the checks of the properties present
        $isRequired = static fn (array $error): bool => ($error['constraint']['name'] ?? null) === 'required';

        return [...array_filter($errors, $isRequired), ...array_filter($errors, static fn (array $error): bool => ! $isRequired($error))];
    }

    /**
     * @param CorvusResultRow $row
     *
     * @return array<string, mixed>
     */
    private function toError(array $row, string $schemaPath, mixed $data): array
    {
        $pointer = $row['instanceLocation'];
        $keyword = $this->keywords->keywordAt($this->jsonPointer->segments($row['evaluationLocation']));
        if ($keyword === null) {
            return $this->errorRow->build($pointer, 'false', []);
        }

        $positional = $this->positional($keyword, $pointer);
        if ($positional !== null) {
            return $positional;
        }

        $isDependency = in_array($keyword, self::DEPENDENCIES, true);
        $schema = $this->schemaOf($row, $schemaPath, $keyword);
        if ($schema === null) {
            return $isDependency
                ? $this->errorRow->build($this->jsonPointer->parent($pointer), 'dependencies', [], $row['message'])
                : $this->errorRow->build($pointer, $keyword, [], $row['message']);
        }

        if ($isDependency) {
            return $this->dependency($schema->{$keyword} ?? null, $pointer, $data);
        }

        [$name, $params] = $this->params->of($keyword, $schema, $this->jsonPointer->valueAt($data, $pointer));

        return $this->errorRow->build($pointer, $name, $params, $row['message']);
    }

    /**
     * Error told by the keyword and the instance location alone.
     *
     * @return array<string, mixed>|null
     */
    private function positional(string $keyword, string $pointer): array|null
    {
        $parent = $this->jsonPointer->parent($pointer);
        $last = $this->jsonPointer->last($pointer);

        return match ($keyword) {
            'required' => $this->errorRow->build($pointer, 'required', ['property' => $last]),
            'additionalProperties' => $this->errorRow->build($parent, 'additionalProp', ['property' => $last]),
            'unevaluatedProperties' => $this->errorRow->build($pointer, 'unevaluatedProperties', ['found' => $last]),
            'unevaluatedItems' => $this->errorRow->build($pointer, 'unevaluatedItems', ['index' => (int) $last]),
            'additionalItems', 'items' => $this->errorRow->build($parent, 'additionalItems', ['item' => $this->jsonPointer->property($parent), 'property' => (int) $last, 'additionalItems' => false]),
            default => null,
        };
    }

    /**
     * Schema object owning the row's keyword; null when it cannot be told for sure.
     * The schema location is relative to the file holding it, which the evaluation
     * location tells.
     *
     * @param CorvusResultRow $row
     */
    private function schemaOf(array $row, string $schemaPath, string $keyword): stdClass|null
    {
        $file = $this->walker->documentOf($schemaPath, $row['evaluationLocation']);
        if ($file === null) {
            return null;
        }

        $schema = $this->jsonPointer->valueAt($this->documents->load($file), $this->jsonPointer->parent($row['schemaLocation']));

        return $schema instanceof stdClass && property_exists($schema, $keyword) ? $schema : null;
    }

    /**
     * Corvus reports the missing dependent property; justinrainbow reports the
     * property that demands it, at the parent.
     *
     * @return array<string, mixed>
     */
    private function dependency(mixed $declared, string $pointer, mixed $data): array
    {
        $missing = $this->jsonPointer->last($pointer);
        $parent = $this->jsonPointer->parent($pointer);
        $params = [];
        if ($declared instanceof stdClass) {
            $owner = $this->jsonPointer->valueAt($data, $parent);
            /** @psalm-suppress MixedAssignment */
            foreach (get_object_vars($declared) as $key => $required) {
                if (is_array($required) && in_array($missing, $required, true) && $owner instanceof stdClass && property_exists($owner, $key)) {
                    $params = ['key' => $key, 'dependency' => $required];
                    break;
                }
            }
        }

        return $this->errorRow->build($parent, 'dependencies', $params);
    }
}
