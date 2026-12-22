package me.stellarletter.enchants.paper;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager;

/**
 * Registry bootstrap: the custom roadtoloop enchantments, the absolute damage type and its
 * bypass tags must exist before worlds load, so they are registered here instead of onEnable.
 */
public final class RoadToLoopBootstrap implements PluginBootstrap {
    @Override
    public void bootstrap(BootstrapContext context) {
        LifecycleEventManager<BootstrapContext> lifecycle = context.getLifecycleManager();
        RegistryBootstrap.register(lifecycle);
    }
}
