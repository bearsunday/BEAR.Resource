<?php

declare(strict_types=1);

namespace BEAR\Resource\Fake;

use BEAR\Resource\ResourceObject;
use Ray\InputQuery\Attribute\Input;

final class FakeInputQueryResource extends ResourceObject
{
    public function onGet(#[Input] UserInput $user, #[Input] string $q = ''): static
    {
        unset($user, $q);

        return $this;
    }
}
