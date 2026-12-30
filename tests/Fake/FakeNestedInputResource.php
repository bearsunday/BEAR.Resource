<?php

declare(strict_types=1);

namespace BEAR\Resource\Fake;

use BEAR\Resource\ResourceObject;
use Ray\InputQuery\Attribute\Input;

final class FakeNestedInputResource extends ResourceObject
{
    public function onGet(#[Input] NestedInput $input): static
    {
        $this->body = ['name' => $input->user->name, 'email' => $input->user->email];

        return $this;
    }
}
