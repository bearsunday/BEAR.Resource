<?php

declare(strict_types=1);

namespace BEAR\Resource\Fake;

use Ray\InputQuery\Attribute\Input;

final class UnionItemsInput
{
    /** @param array<array<string, string>>|string $users */
    public function __construct(
        #[Input(item: UserInput::class)] public array|string $users = 'default',
    ) {
    }
}
