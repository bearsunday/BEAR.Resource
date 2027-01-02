<?php

declare(strict_types=1);

namespace BEAR\Resource\Module;

use BEAR\Resource\Exception\JsonSchemaNotFoundException;
use BEAR\Resource\JsonSchema\FakePerson;
use BEAR\Resource\JsonSchema\FakeUser;
use BEAR\Resource\Uri;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;
use Ray\Di\AbstractModule;
use Ray\Di\Injector;

use function assert;
use function dirname;

final class NoJsonSchemaFallbackModuleTest extends TestCase
{
    /** @return array<string, array{bool}> */
    public static function orders(): array
    {
        return ['installed before' => [true], 'installed after' => [false]];
    }

    #[DataProvider('orders')]
    public function testFileBesideClassIsNotRead(bool $isFirst): void
    {
        $person = (new Injector($this->module($isFirst), __DIR__ . '/tmp'))->getInstance(FakePerson::class);
        assert($person instanceof FakePerson);

        $this->expectException(JsonSchemaNotFoundException::class);
        $person->onGet();
    }

    #[DataProvider('orders')]
    public function testNamedSchemaIsRead(bool $isFirst): void
    {
        $user = (new Injector($this->module($isFirst), __DIR__ . '/tmp'))->getInstance(FakeUser::class);
        assert($user instanceof FakeUser);
        $user->uri = new Uri('app://self/user?id=1');

        $this->assertSame(200, $user->onGet(20)->code);
    }

    private function module(bool $isFirst): AbstractModule
    {
        $fakeDir = dirname(__DIR__) . '/Fake';
        $noFallback = new NoJsonSchemaFallbackModule();
        $jsonSchema = new JsonSchemaModule($fakeDir . '/json_schema', $fakeDir . '/json_validate');
        [$module, $installed] = $isFirst ? [$noFallback, $jsonSchema] : [$jsonSchema, $noFallback];
        $module->install($installed);

        return $module;
    }
}
