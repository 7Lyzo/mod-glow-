package de.glowmod.mixin;

import de.glowmod.GlowConfig;
import de.glowmod.GlowEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    // Entity-Event 35 = Totem ausgeloest, 3 = Lebewesen stirbt
    @Inject(method = "handleEntityEvent", at = @At("HEAD"))
    private void glowmod$entityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread() || mc.level == null) return;
        byte id = packet.getEventId();
        if (id != 35 && id != 3) return;
        Entity e = packet.getEntity(mc.level);
        if (e == null) return;

        if (id == 3) {
            if (e instanceof LivingEntity) GlowEffects.onDeathEvent(e);
            return;
        }

        GlowConfig cfg = GlowConfig.get();
        if (e == mc.player && !cfg.totemIncludeSelf) return;
        GlowEffects.debug("Totem-Pop erkannt");
        GlowEffects.addBurst(e.position().add(0, e.getBbHeight() / 2.0, 0), cfg.totem);
    }
}
