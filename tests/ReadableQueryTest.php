<?php

declare(strict_types=1);

namespace BEAR\Resource;

use BEAR\Resource\Fake\FakeNestedInputResource;
use BEAR\Resource\Fake\NestedInput;
use BEAR\Resource\Fake\UserInput;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;
use Ray\Di\Injector;
use Ray\InputQuery\InputQuery;
use ReflectionMethod;

class ReadableQueryTest extends TestCase
{
    /**
     * @param array<string, mixed> $query
     * @param array<string, mixed> $expected
     */
    #[DataProvider('nestedInputs')]
    public function testNestedInput(array $query, array $expected): void
    {
        $method = new ReflectionMethod(FakeNestedInputResource::class, 'onGet');
        $read = (new ReadableQuery())($method, $query + ['password' => 'secret']);

        $this->assertSame($expected, $read);
        // The query that is left makes the same input
        $input = (new InputQuery(new Injector()))->newInstance(NestedInput::class, $read);
        $this->assertEquals(new NestedInput(new UserInput('n', 'e')), $input);
    }

    /** @return iterable<string, array{array<string, mixed>, array<string, mixed>}> */
    public static function nestedInputs(): iterable
    {
        yield 'array' => [
            ['user' => ['name' => 'n', 'email' => 'e', 'password' => 'secret']],
            ['user' => ['name' => 'n', 'email' => 'e']],
        ];

        yield 'prefix' => [
            ['user_name' => 'n', 'user-email' => 'e', 'user_password' => 'secret'],
            ['user_name' => 'n', 'user-email' => 'e'],
        ];

        yield 'flat' => [
            ['name' => 'n', 'email' => 'e'],
            ['name' => 'n', 'email' => 'e'],
        ];
    }
}
