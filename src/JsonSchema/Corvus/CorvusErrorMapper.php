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
    public function __construct(
        private SchemaDocuments $documents,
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
            $error = $this->toError($row, $schemaPath, $data);
            /** @var array{name: string, params: array<string, mixed>} $constraint */
            $constraint = $error['constraint'];
            // keyword-level summary of unevaluatedProperties; the per-property rows carry the names
            if ($constraint['name'] === 'unevaluatedProperties' && ($constraint['params']['property'] ?? null) === '') {
                continue;
            }

            $errors[] = $error;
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

        $schema = $this->schemaOf($row, $schemaPath);
        if ($keyword === 'required') {
            return $this->errorRow->build($pointer, 'required', ['property' => $this->jsonPointer->last($pointer)]);
        }

        if ($keyword === 'additionalProperties' || $keyword === 'unevaluatedProperties') {
            $name = $keyword === 'additionalProperties' ? 'additionalProp' : 'unevaluatedProperties';

            return $this->errorRow->build($this->jsonPointer->parent($pointer), $name, ['property' => $this->jsonPointer->last($pointer)]);
        }

        if ($keyword === 'additionalItems' || $keyword === 'items') {
            $parent = $this->jsonPointer->parent($pointer);
            $params = ['item' => $this->jsonPointer->property($parent), 'property' => (int) $this->jsonPointer->last($pointer), 'additionalItems' => false];

            return $this->errorRow->build($parent, 'additionalItems', $params);
        }

        if (in_array($keyword, ['dependencies', 'dependentRequired'], true)) {
            return $this->dependency($schema->{$keyword} ?? null, $pointer, $data);
        }

        [$name, $params] = $this->params->of($keyword, $schema, $this->jsonPointer->valueAt($data, $pointer));

        return $this->errorRow->build($pointer, $name, $params, $row['message']);
    }

    /**
     * Schema object owning the row's keyword. The schema location is relative to
     * the document holding it, which the evaluation location tells.
     *
     * @param CorvusResultRow $row
     */
    private function schemaOf(array $row, string $schemaPath): stdClass
    {
        $document = $this->documents->load($this->documents->documentOf($schemaPath, $row['evaluationLocation']));
        $schema = $this->jsonPointer->valueAt($document, $this->jsonPointer->parent($row['schemaLocation']));

        return $schema instanceof stdClass ? $schema : new stdClass();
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
