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
    /** @return array<string, array{AbstractModule}> */
    public static function modules(): array
    {
        $installed = new StatelessResourceModule();
        $installed->install(new ResourceModule('FakeVendor\\Sandbox'));
        $overridden = new ResourceModule('FakeVendor\\Sandbox');
        $overridden->override(new StatelessResourceModule());

        return ['installed first' => [$installed], 'override' => [$overridden]];
    }

    #[DataProvider('modules')]
    public function testBinding(AbstractModule $module): void
    {
        $this->assertInstanceOf(ResourceClient::class, $this->resource($module));
    }

    public function testDefaultIsUnchanged(): void
    {
        $this->assertInstanceOf(Resource::class, $this->resource(new ResourceModule('FakeVendor\\Sandbox')));
    }

    #[DataProvider('modules')]
    public function testMethodIsNotCarriedOver(AbstractModule $module): void
    {
        $resource = $this->resource($module);
        /** @phpstan-ignore property.notFound, expr.resultUnused */
        $resource->post;

        $this->assertSame(Method::GET, $resource->uri('app://self/author')->method); // @phpstan-ignore property.notFound
    }

    #[DataProvider('modules')]
    public function testFluentRequest(AbstractModule $module): void
    {
        $author = $this->resource($module)->get->uri('app://self/author')->withQuery(['id' => 1])->eager->request(); // @phpstan-ignore-line

        $this->assertSame('Aramis', $author->body['name']); // @phpstan-ignore-line
    }

    #[DataProvider('modules')]
    public function testHrefFromGivenResource(AbstractModule $module): void
    {
        $resource = $this->resource($module);
        $author = $resource->get('app://self/author', ['id' => 1]);

        $this->assertSame('app://self/blog?id=12', (string) $resource->href('blog', [], $author)->uri);
    }

    #[DataProvider('modules')]
    public function testHrefNeedsResource(AbstractModule $module): void
    {
        $resource = $this->resource($module);
        $resource->get('app://self/author', ['id' => 1]);

        $this->expectException(AssertionError::class);
        $resource->href('blog');
    }

    private function resource(AbstractModule $module): ResourceInterface
    {
        $resource = (new Injector($module, __DIR__ . '/tmp'))->getInstance(ResourceInterface::class);
        assert($resource instanceof ResourceInterface);

        return $resource;
    }
}
