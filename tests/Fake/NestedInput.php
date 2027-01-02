<?php

declare(strict_types=1);

namespace BEAR\Resource\Fake;

use Ray\InputQuery\Attribute\Input;

final readonly class NestedInput
{
    public function __construct(
        #[Input] public UserInput $user,
        public string $password = 'not an input',
    ) {
    }
}
