package de.glowmod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.glowmod.CleanerStatus;
import de.glowmod.GlowConfig;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cleaner Hit in der Ego-Perspektive (nur Darstellung der eigenen Hand):
 * - statt des Java-Schwungs nach unten stoesst das Item kurz nach vorn und neigt sich nach vorn,
 * - die Hand sinkt nach einem Schlag nicht mehr ab.
 * Treffer, Reichweite, Cooldown und Schaden bleiben unveraendert.
 */
@Mixin(targets = "net.minecraft.client.renderer.ItemInHandRenderer")
public abstract class ItemInHandRendererMixin {

    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F"),
            require = 0)
    private float glowmod$handStaysUp(LocalPlayer player, float partialTick) {
        CleanerStatus.handSeen = true;
        GlowConfig c = GlowConfig.get();
        if (c.modEnabled && c.cleanerHit && c.cleanerKeepHand) return 1.0f;
        return player.getAttackStrengthScale(partialTick);
    }

    /** Java-Schwung abschalten (nur wenn der eigene Stoss sicher eingehaengt ist), sonst nur beschleunigen. */
    @ModifyVariable(method = "swingArm", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private float glowmod$swingArm(float swingProgress) {
        CleanerStatus.armSeen = true;
        CleanerStatus.zeroed = false;
        CleanerStatus.cleanerSwing = 0.0f;
        GlowConfig c = GlowConfig.get();
        if (!c.modEnabled || !c.cleanerHit) return swingProgress;
        float p = CleanerStatus.speedUp(swingProgress);
        if (CleanerStatus.leanInstalled) {
            CleanerStatus.cleanerSwing = p;
            CleanerStatus.zeroed = true;
            return 0.0f;
        }
        return p;
    }

    /** Eigener Bedrock-aehnlicher Schlag: nach vorn und leicht zur Mitte, nicht nach unten. */
    @Inject(method = "swingArm", at = @At("TAIL"), require = 0)
    private void glowmod$forwardPush(float swingProgress, PoseStack poseStack, int sign, HumanoidArm arm, CallbackInfo ci) {
        CleanerStatus.leanInstalled = true;
        if (!CleanerStatus.zeroed) return;
        float p = CleanerStatus.cleanerSwing;
        if (p <= 0.0f) return;
        GlowConfig c = GlowConfig.get();
        float push = Math.max(0.0f, c.cleanerPush);
        float tilt = Math.max(0.0f, c.cleanerTilt);
        float s = (float) Math.sin(Math.sqrt(p) * Math.PI);   // schnell zur Mitte, weich zurueck
        // wie in Bedrock: das Item geht zur Bildmitte und nach vorn, statt nach unten aus dem Bild.
        // Keine Drehung um die Hochachse, damit man nicht auf die Seite des Items schaut.
        poseStack.translate(-sign * 0.32f * s * push, -0.04f * s * push, -0.25f * s * push);
        poseStack.mulPose(Axis.ZP.rotationDegrees(sign * 40.0f * s * tilt));    // schraeg Richtung Fadenkreuz kippen
        poseStack.mulPose(Axis.XP.rotationDegrees(-30.0f * s * push));          // gerade nach vorn neigen
    }
}
