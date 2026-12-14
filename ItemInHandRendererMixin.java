package de.glowmod.mixin;

import de.glowmod.GlowConfig;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Cleaner Hit, Teil 2: die Hand sinkt nach einem Schlag nicht mehr ab (in Java wegen des Angriffs-Cooldowns).
 * Aendert nur die Darstellung der Hand; der Cooldown selbst bleibt unberuehrt.
 */
@Mixin(targets = "net.minecraft.client.renderer.ItemInHandRenderer")
public abstract class ItemInHandRendererMixin {

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F"),
            require = 0)
    private float glowmod$handStaysUp(LocalPlayer player, float partialTick) {
        GlowConfig c = GlowConfig.get();
        if (c.cleanerHit && c.cleanerKeepHand) return 1.0f;
        return player.getAttackStrengthScale(partialTick);
    }
}
