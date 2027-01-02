<?php

declare(strict_types=1);

namespace BEAR\Resource\Fake;

use ArrayObject;
use Ray\InputQuery\Attribute\Input;

final readonly class ItemsInput
{
    /**
     * @param ArrayObject<array-key, UserInput> $users
     * @param array<UserInput>                  $members
     */
    public function __construct(
        #[Input(item: UserInput::class)] public ArrayObject $users,
        #[Input(item: UserInput::class)] public array $members = [],
    ) {
    }
}
