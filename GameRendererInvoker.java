package de.glowmod.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Zugriff auf die Bildfilter (Post-Effekte) von Minecraft, fuer die Farbsaettigung. */
@Mixin(GameRenderer.class)
public interface GameRendererInvoker {
    @Invoker("setPostEffect")
    void glowmod$setPostEffect(Identifier id);

    @Invoker("clearPostEffect")
    void glowmod$clearPostEffect();
}
