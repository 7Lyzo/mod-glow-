package de.glowmod.mixin;

import de.glowmod.GlowConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Cleaner Hit, Teil 1: macht nur die Schwung-Animation der eigenen Hand schneller.
 * Beeinflusst ausschliesslich die Darstellung, keine Treffer, Reichweite oder Schaden.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(method = "getAttackAnim", at = @At("RETURN"), cancellable = true, require = 0)
    private void glowmod$cleanerSwing(float partialTick, CallbackInfoReturnable<Float> cir) {
        GlowConfig c = GlowConfig.get();
        if (!c.cleanerHit) return;
        if ((Object) this != Minecraft.getInstance().player) return;
        float p = cir.getReturnValue();
        if (p <= 0.0f) return;
        cir.setReturnValue(Math.min(1.0f, p * Math.max(1.0f, c.cleanerSpeed)));
    }
}
