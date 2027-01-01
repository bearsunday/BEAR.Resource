<?php

declare(strict_types=1);

namespace BEAR\Resource\Module;

use AssertionError;
use BEAR\Resource\Method;
use BEAR\Resource\Resource;
use BEAR\Resource\ResourceClient;
use BEAR\Resource\ResourceInterface;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;
use Ray\Di\AbstractModule;
use Ray\Di\Injector;

use function assert;

final class StatelessResourceModuleTest extends TestCase
{
    /** @return array<string, array{bool}> */
    public static function ways(): array
    {
        return ['installed first' => [false], 'override' => [true]];
    }

    #[DataProvider('ways')]
    public function testBinding(bool $isOverride): void
    {
        $this->assertInstanceOf(ResourceClient::class, $this->resource($this->module($isOverride)));
    }

    public function testDefaultIsUnchanged(): void
    {
        $this->assertInstanceOf(Resource::class, $this->resource(new ResourceModule('FakeVendor\\Sandbox')));
    }

    #[DataProvider('ways')]
    public function testMethodIsNotCarriedOver(bool $isOverride): void
    {
        $resource = $this->resource($this->module($isOverride));
        /** @phpstan-ignore property.notFound, expr.resultUnused */
        $resource->post;

        $this->assertSame(Method::GET, $resource->uri('app://self/author')->method); // @phpstan-ignore property.notFound
    }

    #[DataProvider('ways')]
    public function testFluentRequest(bool $isOverride): void
    {
        $author = $this->resource($this->module($isOverride))->get->uri('app://self/author')->withQuery(['id' => 1])->eager->request(); // @phpstan-ignore-line

        $this->assertSame('Aramis', $author->body['name']); // @phpstan-ignore-line
    }

    #[DataProvider('ways')]
    public function testHrefFromGivenResource(bool $isOverride): void
    {
        $resource = $this->resource($this->module($isOverride));
        $author = $resource->get('app://self/author', ['id' => 1]);

        $this->assertSame('app://self/blog?id=12', (string) $resource->href('blog', [], $author)->uri);
    }

    #[DataProvider('ways')]
    public function testHrefNeedsResource(bool $isOverride): void
    {
        $resource = $this->resource($this->module($isOverride));
        $resource->get('app://self/author', ['id' => 1]);

        $this->expectException(AssertionError::class);
        $resource->href('blog');
    }

    private function module(bool $isOverride): AbstractModule
    {
        $resource = new ResourceModule('FakeVendor\\Sandbox');
        $stateless = new StatelessResourceModule();
        if ($isOverride) {
            $resource->override($stateless);

            return $resource;
        }

        $stateless->install($resource);

        return $stateless;
    }

    private function resource(AbstractModule $module): ResourceInterface
    {
        $resource = (new Injector($module, __DIR__ . '/tmp'))->getInstance(ResourceInterface::class);
        assert($resource instanceof ResourceInterface);

        return $resource;
    }
}
