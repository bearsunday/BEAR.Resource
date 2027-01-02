<?php

declare(strict_types=1);

namespace BEAR\Resource;

use BEAR\Resource\Annotation\ResourceParam;
use BEAR\Resource\Fake\FakeNestedInputResource;
use BEAR\Resource\Fake\ItemsInput;
use BEAR\Resource\Fake\NestedInput;
use BEAR\Resource\Fake\UnionItemsInput;
use BEAR\Resource\Fake\UserEmailInput;
use BEAR\Resource\Fake\UserInput;
use BEAR\Resource\Fake\UserNameInput;
use PHPUnit\Framework\Attributes\DataProvider;
use PHPUnit\Framework\TestCase;
use Ray\Di\Injector;
use Ray\InputQuery\Attribute\Input;
use Ray\InputQuery\InputQuery;
use ReflectionMethod;

use function array_keys;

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

    public function testIntegerKey(): void
    {
        $query = (new Uri('app://self/user?name=n&email=e&0=x'))->query;

        $this->assertContains(0, array_keys($query));
        $this->assertSame(['name' => 'n', 'email' => 'e'], $this->read(new FakeNestedInputResource(), $query));
    }

    public function testItems(): void
    {
        $user = ['name' => 'n', 'email' => 'e'];
        $ro = new class {
            public function onGet(#[Input]
            ItemsInput $input,): void
            {
                unset($input);
            }
        };
        $sent = $user + ['password' => 'secret'];
        $read = $this->read($ro, ['users' => ['a' => $sent, 'b' => $sent], 'members' => [$sent]]);

        $this->assertSame(['users' => ['a' => $user, 'b' => $user], 'members' => [$user]], $read);
        /** @var ItemsInput $input */
        $input = (new InputQuery(new Injector()))->newInstance(ItemsInput::class, $read);
        $this->assertEquals(new UserInput('n', 'e'), $input->users['b']);
        $this->assertSame([], $this->read($ro, ['users' => 'not an array']));
    }

    public function testItemsOfAnotherTypeAreReadAsTheyAre(): void
    {
        $ro = new class {
            public function onGet(#[Input]
            UnionItemsInput $input,): void
            {
                unset($input);
            }
        };

        foreach (['all', [['name' => 'n', 'extra' => 'x']]] as $users) {
            $read = $this->read($ro, ['users' => $users, 'password' => 'secret']);

            $this->assertSame(['users' => $users], $read);
            $input = (new InputQuery(new Injector()))->newInstance(UnionItemsInput::class, $read);
            $this->assertEquals(new UnionItemsInput($users), $input);
        }
    }

    public function testTwoInputsOfTheSameArray(): void
    {
        $ro = new class {
            public function onGet(#[Input]
            UserNameInput $name, #[Input]
            UserEmailInput $email,): void
            {
                unset($name, $email);
            }
        };
        $read = $this->read($ro, ['user' => ['name' => 'n', 'email' => 'e', 'password' => 'secret']]);

        $this->assertSame(['user' => ['name' => 'n', 'email' => 'e']], $read);
    }

    public function testScalarInputHasNoSnakeCase(): void
    {
        $ro = new class {
            public function onGet(#[Input]
            string $userId = '',): void
            {
                unset($userId);
            }
        };

        $this->assertSame(['userId' => '1'], $this->read($ro, ['userId' => '1', 'user_id' => '2']));
    }

    public function testResourceParam(): void
    {
        $ro = new class {
            #[ResourceParam(uri: 'app://self/login{?name,lang*}#id', param: 'id', templated: true)]
            public function onGet(
                string $id,
                #[ResourceParam(uri: 'app://self/{city:3}#zip', templated: true)]
                string $zip,
                #[ResourceParam(uri: 'app://self/{plain}#plain')]
                string $plain,
            ): void {
                unset($id, $zip, $plain);
            }
        };
        $sent = ['name' => 'n', 'lang' => 'ja', 'city' => 'kyoto'];

        $this->assertSame($sent, $this->read($ro, $sent + ['id' => '1', 'zip' => '2', 'plain' => '3']));
    }

    /**
     * @param array<string, mixed> $query
     *
     * @return array<string, mixed>
     */
    private function read(object $ro, array $query): array
    {
        return (new ReadableQuery())(new ReflectionMethod($ro, 'onGet'), $query);
    }
}
