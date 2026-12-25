package com.forsakenmagic.client;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Draws a Botania cosmetic attached to the Ring of Nutrition or Sub Collar with that cosmetic's own Botania renderer, as Botania does for its baubles. */
public final class RingCosmeticRenderer implements ICurioRenderer {
    public static void init(IEventBus modBus) {
        if (!com.forsakenmagic.compat.BotaniaCompat.loaded()) {
            return;
        }
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(
                () -> {
                    CuriosRendererRegistry.register(FMRegistry.RING_NUTRITION.get(), RingCosmeticRenderer::new);
                    CuriosRendererRegistry.register(FMRegistry.SUB_COLLAR.get(), RingCosmeticRenderer::new);
                }));
        // Botania names the attached cosmetic while shift is held, as the original ring did.
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) -> {
            ItemStack cosmetic = com.forsakenmagic.compat.RingCosmetic.of(e.getItemStack());
            if (!cosmetic.isEmpty() && net.minecraft.client.gui.screens.Screen.hasShiftDown()) {
                e.getToolTip().add(net.minecraft.network.chat.Component.translatable("tooltip.forsakenmagic.cosmetic", cosmetic.getHoverName())
                        .withStyle(net.minecraft.ChatFormatting.GREEN));
            }
        });
    }

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(ItemStack stack, SlotContext slot, PoseStack pose,
            RenderLayerParent<T, M> parent, MultiBufferSource buffers, int light, float limbSwing, float limbSwingAmount,
            float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack cosmetic = com.forsakenmagic.compat.RingCosmetic.of(stack);
        if (cosmetic.isEmpty()) {
            return;
        }
        CuriosRendererRegistry.getRenderer(cosmetic.getItem()).ifPresent(r -> {
            pose.pushPose();
            r.render(cosmetic, slot, pose, parent, buffers, light, limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch);
            pose.popPose();
        });
    }
}
