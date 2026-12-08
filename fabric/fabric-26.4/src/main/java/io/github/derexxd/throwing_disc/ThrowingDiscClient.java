package io.github.derexxd.throwing_disc;

import io.github.derexxd.throwing_disc.client.renderer.ThrowingDiscRenderer;
import io.github.derexxd.throwing_disc.entity.ModEntities;
import io.github.derexxd.throwing_disc.entity.ThrowingDiscEntity;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;

public class ThrowingDiscClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Registry.register(
                BuiltInClientRegistries.ENTITY_RENDERER,
                ModEntities.THROWING_DISC_KEY.identifier(),
                (EntityRendererProvider<ThrowingDiscEntity>) ThrowingDiscRenderer::new
        );
    }
}
