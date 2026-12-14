package de.glowmod.mixin;

import de.glowmod.CleanerStatus;
import de.glowmod.GlowConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Cleaner Hit, Ersatz-Hook: beschleunigt die Schwung-Animation der eigenen Hand, falls der
 * Hand-Renderer-Hook nicht greift. Nur Darstellung, keine Treffer, Reichweite oder Schaden.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "getAttackAnim", at = @At("RETURN"), cancellable = true, require = 0)
    private void glowmod$cleanerSwing(float partialTick, CallbackInfoReturnable<Float> cir) {
        GlowConfig c = GlowConfig.get();
        if (!c.modEnabled || !c.cleanerHit) return;
        if (CleanerStatus.armSeen) return;   // der Hand-Renderer beschleunigt schon selbst
        if ((Object) this != Minecraft.getInstance().player) return;
        float p = cir.getReturnValue();
        if (p <= 0.0f) return;
        CleanerStatus.swingSeen = true;
        cir.setReturnValue(CleanerStatus.speedUp(p));
    }
}
