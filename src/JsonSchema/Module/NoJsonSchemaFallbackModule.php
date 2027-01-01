<?php

declare(strict_types=1);

namespace BEAR\Resource\Module;

use Override;
use Ray\Di\AbstractModule;

/** `#[JsonSchema]` without `schema` does not look for a file beside the class */
final class NoJsonSchemaFallbackModule extends AbstractModule
{
    /**
     * {@inheritDoc}
     */
    #[Override]
    protected function configure(): void
    {
        $this->bind()->annotatedWith('json_schema_fallback')->toInstance(false);
    }
}
