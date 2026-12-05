<?php

declare(strict_types=1);

namespace BEAR\Resource\JsonSchema\Corvus;

use BEAR\Resource\Types;

use function array_filter;
use function array_map;
use function array_values;
use function in_array;
use function str_starts_with;

/**
 * Keeps the Corvus result rows that carry the actual keyword failure: drops
 * subschema wrapper rows, rows inside anyOf/oneOf/not/contains/if, rows
 * that have a failing descendant, and keyword-level summaries of per-property
 * or per-item rows.
 *
 * @internal
 * @psalm-import-type CorvusResultRow from Types
 */
final class ResultLeaves
{
    private const WRAPPER_MESSAGE = 'The value was expected to match the subschema.';

    /** Keywords whose sub-results are alternatives, not errors of their own. */
    private const OPAQUE = ['anyOf', 'oneOf', 'not', 'contains', 'if'];

    public function __construct(
        private SchemaKeywords $keywords,
        private JsonPointer $jsonPointer,
    ) {
    }

    /**
     * @param list<CorvusResultRow> $rows
     *
     * @return list<CorvusResultRow>
     */
    public function of(array $rows): array
    {
        $kept = $this->failures($rows, $this->opaquePrefixes($rows));
        $locations = array_map(static fn (array $row): string => $row['evaluationLocation'], $kept);
        $leaves = [];
        foreach ($kept as $row) {
            if ($this->hasDescendant($row['evaluationLocation'], $locations)) {
                continue;
            }

            $leaves[] = $row;
        }

        return array_values(array_filter($leaves, fn (array $row): bool => ! $this->isSummary($row, $leaves)));
    }

    /**
     * @param CorvusResultRow       $row
     * @param list<CorvusResultRow> $leaves
     */
    private function isSummary(array $row, array $leaves): bool
    {
        $prefix = $row['instanceLocation'] . '/';
        foreach ($leaves as $other) {
            if ($other['evaluationLocation'] === $row['evaluationLocation'] && str_starts_with($other['instanceLocation'], $prefix)) {
                return true;
            }
        }

        return false;
    }

    /**
     * @param list<CorvusResultRow> $rows
     *
     * @return list<string>
     */
    private function opaquePrefixes(array $rows): array
    {
        $prefixes = [];
        foreach ($rows as $row) {
            if ($row['isMatch'] || ! $this->isOpaque($row['evaluationLocation'])) {
                continue;
            }

            $prefixes[] = $row['evaluationLocation'] . '/';
        }

        return $prefixes;
    }

    /**
     * Failing rows outside opaque keywords, one per evaluation and instance location.
     *
     * @param list<CorvusResultRow> $rows
     * @param list<string>          $opaque
     *
     * @return list<CorvusResultRow>
     */
    private function failures(array $rows, array $opaque): array
    {
        $kept = [];
        foreach ($rows as $row) {
            $location = $row['evaluationLocation'];
            if ($row['isMatch'] || $location === '' || $row['message'] === self::WRAPPER_MESSAGE || $this->isInside($location, $opaque)) {
                continue;
            }

            $kept[$location . '|' . $row['instanceLocation']] = $row;
        }

        return array_values($kept);
    }

    private function isOpaque(string $location): bool
    {
        return in_array($this->keywords->keywordAt($this->jsonPointer->segments($location)), self::OPAQUE, true);
    }

    /** @param list<string> $prefixes */
    private function isInside(string $location, array $prefixes): bool
    {
        foreach ($prefixes as $prefix) {
            if (str_starts_with($location, $prefix)) {
                return true;
            }
        }

        return false;
    }

    /** @param list<string> $locations */
    private function hasDescendant(string $location, array $locations): bool
    {
        $prefix = $location . '/';
        foreach ($locations as $other) {
            if (str_starts_with($other, $prefix)) {
                return true;
            }
        }

        return false;
    }
}
