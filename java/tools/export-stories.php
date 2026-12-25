<?php

/**
 * Writes the rows of a flow of BEAR.Kata's Stories.php as JSON, so that PHP and Java read the same story.
 *
 * Usage: php tools/export-stories.php <Stories.php> <flow>
 */

declare(strict_types=1);

[, $file, $flow] = $argv;
require $file;

$rows = [];
foreach (MyVendor\Todo\Story\Stories::followable() + MyVendor\Todo\Story\Stories::apiOnly() as $name => $row) {
    if (in_array($flow, (array) ($row['flow'] ?? []), true)) {
        $rows[] = ['name' => $name] + $row;
    }
}

echo json_encode($rows, JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE | JSON_THROW_ON_ERROR), "\n";
