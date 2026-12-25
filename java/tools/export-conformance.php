<?php

/**
 * Writes what the PHP client of BEAR.Resource answers for its own test resources, for the Java client to be compared with.
 *
 * Usage, with a clone of https://github.com/bearsunday/BEAR.Resource after `composer install` there (the package has no tests):
 *   php tools/export-conformance.php <BEAR.Resource> > spring-boot-starter/src/test/resources/conformance.json
 */

declare(strict_types=1);

use BEAR\Resource\Module\EmbedResourceModule;
use BEAR\Resource\Module\HalModule;
use BEAR\Resource\Module\ResourceModule;
use BEAR\Resource\ResourceInterface;
use Ray\Di\Injector;

require $argv[1] . '/vendor/autoload.php';
error_reporting(E_ALL & ~E_DEPRECATED);

$uris = [
    'app://self/blog?id=11#link=crawl:tree',
    'app://self/blog?id=16#link=crawl:tree',
    'app://self/blog?id=11#link=self:post',
    'app://self/blog?id=11#link=new:post',
    'app://self/blog?id=11#link=self:post,crawl:tree',
    'app://self/batch/article?id=1#link=crawl:comment-tree',
    'app://self/batch/article?id=2#link=crawl:comment-tree',
    'app://self/batch/article?id=99#link=crawl:comment-tree',
    'app://self/bird/canary',
    'app://self/bird/birds?id=1',
    'app://self/bird/embed-birds?id=1',
    'app://self/bird/self-link?id=1',
];
$resource = (new Injector(new HalModule(new EmbedResourceModule(new ResourceModule('FakeVendor\Sandbox')))))->getInstance(ResourceInterface::class);
$answers = [];
foreach ($uris as $uri) {
    $ro = $resource->get($uri);
    $answers[] = ['uri' => $uri, 'code' => $ro->code, 'hal' => json_decode((string) $ro, false, 512, JSON_THROW_ON_ERROR)];
}

echo json_encode($answers, JSON_PRETTY_PRINT | JSON_UNESCAPED_SLASHES | JSON_THROW_ON_ERROR), "\n";
