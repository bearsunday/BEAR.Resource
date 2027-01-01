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
    /** @return array<string, array{AbstractModule}> */
    public static function modules(): array
    {
        $before = new NoJsonSchemaFallbackModule();
        $before->install(self::jsonSchemaModule());
        $after = self::jsonSchemaModule();
        $after->install(new NoJsonSchemaFallbackModule());

        return ['installed before' => [$before], 'installed after' => [$after]];
    }

    #[DataProvider('modules')]
    public function testFileBesideClassIsNotRead(AbstractModule $module): void
    {
        $person = (new Injector($module, __DIR__ . '/tmp'))->getInstance(FakePerson::class);
        assert($person instanceof FakePerson);

        $this->expectException(JsonSchemaNotFoundException::class);
        $person->onGet();
    }

    #[DataProvider('modules')]
    public function testNamedSchemaIsRead(AbstractModule $module): void
    {
        $user = (new Injector($module, __DIR__ . '/tmp'))->getInstance(FakeUser::class);
        assert($user instanceof FakeUser);
        $user->uri = new Uri('app://self/user?id=1');

        $this->assertSame(200, $user->onGet(20)->code);
    }

    private static function jsonSchemaModule(): JsonSchemaModule
    {
        $fakeDir = dirname(__DIR__) . '/Fake';

        return new JsonSchemaModule($fakeDir . '/json_schema', $fakeDir . '/json_validate');
    }
}
