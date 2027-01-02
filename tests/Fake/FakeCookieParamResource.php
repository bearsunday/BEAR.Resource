<?php

declare(strict_types=1);

namespace BEAR\Resource\Fake;

use BEAR\Resource\ResourceObject;
use Ray\WebContextParam\Annotation\CookieParam;

final class FakeCookieParamResource extends ResourceObject
{
    public function onGet(#[CookieParam('sid')] string $session): static
    {
        unset($session);

        return $this;
    }
}
