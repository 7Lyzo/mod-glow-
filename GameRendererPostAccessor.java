package de.glowmod.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Liest aus, welcher Bildfilter gerade aktiv ist (damit z.B. die Creeper-Sicht nicht ueberschrieben wird). */
@Mixin(GameRenderer.class)
public interface GameRendererPostAccessor {
    @Accessor("postEffectId")
    Identifier glowmod$getPostEffectId();
}
