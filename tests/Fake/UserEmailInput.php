<?php

declare(strict_types=1);

namespace BEAR\Resource\Fake;

use Ray\InputQuery\Attribute\Input;

final readonly class UserEmailInput
{
    public function __construct(
        #[Input] public EmailInput $user,
    ) {
    }
}
