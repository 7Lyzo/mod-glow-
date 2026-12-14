package de.glowmod.mixin;

import de.glowmod.CleanerStatus;
import de.glowmod.GlowConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cleaner Hit: Hand bleibt oben.
 * Java senkt die Hand nach jedem Schlag ab, solange der Angriffs-Cooldown laeuft. Bei Schwertern,
 * Aexten usw. ist der Cooldown lang, deshalb sackt das Item dort deutlich nach unten weg.
 * Hier wird die Handhoehe nach jedem Tick wieder auf "ganz oben" gesetzt, solange das gleiche Item
 * in der Hand ist (beim Item-Wechsel bleibt die normale Animation). Nur Darstellung.
 */
@Mixin(targets = "net.minecraft.client.renderer.ItemInHandRenderer")
public abstract class ItemInHandRendererHandMixin {

    @Shadow private float mainHandHeight;
    @Shadow private float oMainHandHeight;
    @Shadow private ItemStack mainHandItem;

    @Inject(method = "tick", at = @At("TAIL"), require = 0)
    private void glowmod$keepHandUp(CallbackInfo ci) {
        CleanerStatus.handSeen = true;
        GlowConfig c = GlowConfig.get();
        if (!(c.modEnabled && c.cleanerHit && c.cleanerKeepHand)) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        if (ItemStack.matches(this.mainHandItem, player.getMainHandItem())) {
            this.mainHandHeight = 1.0f;
            this.oMainHandHeight = 1.0f;
        }
    }
}
