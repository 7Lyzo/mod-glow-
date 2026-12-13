package de.glowmod;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.lwjgl.glfw.GLFW;

public class GlowMod implements ClientModInitializer {

    public static KeyMapping OPEN_MENU;

    @Override
    public void onInitializeClient() {
        GlowConfig.load();

        OPEN_MENU = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.glowmod.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            GlowEffects.tick();
            while (OPEN_MENU.consumeClick()) {
                mc.setScreen(new GlowConfigScreen(mc.screen));
            }
        });

        // Block platziert -> Rand leuchtet kurz auf
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (player instanceof LocalPlayer) {
                ItemStack stack = player.getItemInHand(hand);
                if (stack.getItem() instanceof BlockItem) {
                    BlockPlaceContext ctx = new BlockPlaceContext(player, hand, stack, hit);
                    if (ctx.canPlace()) GlowEffects.addBlockFlash(ctx.getClickedPos());
                }
            }
            return InteractionResult.PASS;
        });

        // Mace-Treffer -> Ring
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (player instanceof LocalPlayer
                    && player.getMainHandItem().is(Items.MACE)
                    && entity instanceof LivingEntity) {
                GlowEffects.addRing(entity.position().add(0, entity.getBbHeight() / 2.0, 0), GlowConfig.get().mace);
            }
            return InteractionResult.PASS;
        });
    }
}
