package de.glowmod;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

public class GlowMod implements ClientModInitializer {

    public static KeyMapping OPEN_MENU;
    public static KeyMapping TEST_EFFECTS;

    @Override
    public void onInitializeClient() {
        GlowConfig.load();

        // Effekte werden als saubere Geometrie in der Welt gezeichnet (kein Partikelsystem)
        WorldRenderEvents.AFTER_ENTITIES.register(GlowRenderer::render);

        OPEN_MENU = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.glowmod.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, KeyMapping.Category.MISC));

        TEST_EFFECTS = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.glowmod.test", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            GlowEffects.tick();
            SaturationControl.tick(mc);
            while (OPEN_MENU.consumeClick()) {
                mc.setScreen(new GlowConfigScreen(mc.screen));
            }
            // Test-Taste: loest alle Effekte an dir selbst aus (Welle am besten in F5 sichtbar)
            while (TEST_EFFECTS.consumeClick()) {
                LocalPlayer me = mc.player;
                if (me != null) {
                    GlowEffects.debug("Test-Taste J");
                    GlowConfig cfg = GlowConfig.get();
                    GlowEffects.addRing(me.position().add(0, 0.15, 0), cfg.mace);
                    GlowEffects.addBurst(me.position().add(0, me.getBbHeight() * 0.5, 0), cfg.totem);
                    GlowEffects.triggerFinisher(me, true);
                    GlowEffects.addHitWave(me, me.position().add(0, me.getBbHeight() * 0.7, 0), cfg.hit);
                    HitResult hr = mc.hitResult;
                    if (hr instanceof BlockHitResult bhr && hr.getType() == HitResult.Type.BLOCK) {
                        GlowEffects.addBlockFlash(bhr.getBlockPos(), bhr.getLocation());
                    }
                }
            }
        });

        // Block platziert -> Rand leuchtet kurz auf
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (player instanceof LocalPlayer && GlowConfig.get().modEnabled) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.getItem() instanceof BlockItem) {
                    BlockPlaceContext ctx = new BlockPlaceContext(player, hand, stack, hit);
                    if (ctx.canPlace()) {
                        GlowEffects.debug("Block platziert");
                        GlowEffects.addBlockFlash(ctx.getClickedPos(), hit.getLocation());
                    }
                }
            }
            return InteractionResult.PASS;
        });

        // Treffer -> Impulswelle ueber den Gegner; mit Mace zusaetzlich Ring nach aussen;
        // Treffer auf einen End-Crystal -> kleine Druckwelle genau am Fadenkreuz
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!(player instanceof LocalPlayer)) return InteractionResult.PASS;
            GlowConfig cfg = GlowConfig.get();
            if (!cfg.modEnabled) return InteractionResult.PASS;
            if (entity instanceof LivingEntity target && target != player) {
                Vec3 hp = crosshairHitPoint(player, target, hit);
                GlowEffects.debug("Treffer auf " + target.getName().getString());
                GlowEffects.addHitWave(target, hp, cfg.hit);
                GlowEffects.noteHit(target);
                if (player.getMainHandItem().is(Items.MACE)) {
                    GlowEffects.debug("Mace-Treffer");
                    GlowEffects.addRing(target.position().add(0, 0.15, 0), cfg.mace);
                }
            } else if (entity instanceof EndCrystal) {
                GlowEffects.debug("Crystal-Treffer");
                GlowEffects.addHitWave(entity, crosshairHitPoint(player, entity, hit), cfg.crystal);
            }
            return InteractionResult.PASS;
        });
    }

    /** Treffpunkt genau dort, wo das Fadenkreuz die Hitbox trifft. */
    private static Vec3 crosshairHitPoint(Player player, Entity target, EntityHitResult hit) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(7.0));
        Optional<Vec3> ray = target.getBoundingBox().clip(eye, end);
        if (ray.isPresent()) return ray.get();
        if (hit != null) return hit.getLocation();
        return target.position().add(0, target.getBbHeight() * 0.65, 0);
    }
}
