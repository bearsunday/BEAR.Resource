<?php

declare(strict_types=1);

namespace BEAR\Resource\Module;

use BEAR\Resource\ResourceClient;
use BEAR\Resource\ResourceInterface;
use Override;
use Ray\Di\AbstractModule;
use Ray\Di\Scope;

final class StatelessResourceModule extends AbstractModule
{
    /**
     * {@inheritDoc}
     */
    #[Override]
    protected function configure(): void
    {
        $this->bind(ResourceInterface::class)->to(ResourceClient::class)->in(Scope::SINGLETON);
    }
}
