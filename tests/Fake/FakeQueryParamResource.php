<?php

declare(strict_types=1);

namespace BEAR\Resource\Fake;

use BEAR\Resource\ResourceObject;
use Ray\WebContextParam\Annotation\QueryParam;

final class FakeQueryParamResource extends ResourceObject
{
    public function onGet(#[QueryParam('q')] string $keyword): static
    {
        unset($keyword);

        return $this;
    }
}
