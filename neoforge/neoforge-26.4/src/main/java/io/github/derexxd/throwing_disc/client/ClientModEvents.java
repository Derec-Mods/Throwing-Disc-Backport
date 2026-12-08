package io.github.derexxd.throwing_disc.client;

import io.github.derexxd.throwing_disc.client.renderer.ThrowingDiscRenderer;
import io.github.derexxd.throwing_disc.entity.ModEntities;
import io.github.derexxd.throwing_disc.entity.ThrowingDiscEntity;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.registries.RegisterEvent;

public class ClientModEvents {
    public static void registerRenderers(RegisterEvent event) {
        event.register(
                BuiltInClientRegistries.ENTITY_RENDERER.key(),
                ModEntities.THROWING_DISC.getId(),
                () -> (EntityRendererProvider<ThrowingDiscEntity>) ThrowingDiscRenderer::new
        );
    }
}
