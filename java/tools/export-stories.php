<?php

/**
 * Writes the rows of a Stories.php of BEAR.Kata as JSON, so that PHP and Java read the same stories.
 *
 * Usage: php tools/export-stories.php <Stories.php> [flow]
 */

declare(strict_types=1);

$file = $argv[1];
$flow = $argv[2] ?? null;
if (preg_match('/^namespace\s+([^;\s]+);/m', (string) file_get_contents($file), $match) !== 1) {
    fwrite(STDERR, "No namespace in {$file}\n");
    exit(1);
}

// A row may take a value from a class beside Stories.php
spl_autoload_register(static function (string $class) use ($file): void {
    $path = dirname($file) . '/' . basename(strtr($class, '\\', '/')) . '.php';
    if (is_file($path)) {
        require $path;
    }
});
require $file;
$stories = $match[1] . '\Stories';

$rows = [];
foreach (['followable' => false, 'apiOnly' => true] as $kind => $apiOnly) {
    foreach ($stories::$kind() as $name => $row) {
        $flows = (array) ($row['flow'] ?? []);
        if ($flow !== null && ! in_array($flow, $flows, true)) {
            continue;
        }

        // Who signs in, which an application with a login names by the title of the row
        $actor = method_exists($stories, 'actor') ? ['actor' => $stories::actor($name)] : [];
        $rows[] = ['name' => $name, 'flow' => $flows, 'body' => (object) $row['body']] + $row + $actor + ['apiOnly' => $apiOnly];
    }
}

echo json_encode($rows, JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE | JSON_THROW_ON_ERROR), "\n";
