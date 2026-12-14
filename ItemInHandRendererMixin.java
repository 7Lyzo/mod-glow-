package de.glowmod.mixin;

import de.glowmod.CleanerStatus;
import de.glowmod.GlowConfig;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Cleaner Hit in der Ego-Perspektive (nur Darstellung der eigenen Hand):
 * 1. der Schwung laeuft schneller ab,
 * 2. die Hand sinkt nach einem Schlag nicht mehr ab (in Java wegen des Angriffs-Cooldowns).
 */
@Mixin(targets = "net.minecraft.client.renderer.ItemInHandRenderer")
public abstract class ItemInHandRendererMixin {

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F"),
            require = 0)
    private float glowmod$handStaysUp(LocalPlayer player, float partialTick) {
        CleanerStatus.handSeen = true;
        GlowConfig c = GlowConfig.get();
        if (c.cleanerHit && c.cleanerKeepHand) return 1.0f;
        return player.getAttackStrengthScale(partialTick);
    }

    @ModifyVariable(method = "swingArm", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float glowmod$swingArm(float swingProgress) {
        CleanerStatus.armSeen = true;
        if (!GlowConfig.get().cleanerHit) return swingProgress;
        return CleanerStatus.speedUp(swingProgress);
    }
}
