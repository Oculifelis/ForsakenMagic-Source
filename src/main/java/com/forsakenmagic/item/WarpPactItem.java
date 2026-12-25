package com.forsakenmagic.item;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.compat.FMCompat;
import com.leclowndu93150.thaumaturge.api.warp.IPlayerWarp;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Warp Pact (Witchery compat, new, 0.17): a Demon Heart bound with a vice crystal. Signing it (use) spends it and holds
 * the player's warp where it is for a day, or until they die: warp gained while the pact runs is taken back, warp lost stays lost. Demons
 * ({@code #forsakenmagic:pact_hunters}, Witchery's demonic creatures by default) hunt a pact holder on sight.
 */
public class WarpPactItem extends Item {
    public static final TagKey<EntityType<?>> HUNTERS = TagKey.create(Registries.ENTITY_TYPE, ForsakenMagic.id("pact_hunters"));
    private static final String TAG = "forsakenmagic_warp_pact";
    private static final WarpType[] TYPES = {WarpType.PERMANENT, WarpType.NORMAL, WarpType.TEMPORARY};

    public WarpPactItem(Properties properties) {
        super(properties);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(WarpPactItem::onTick);
        NeoForge.EVENT_BUS.addListener(WarpPactItem::onClone);
        NeoForge.EVENT_BUS.addListener(WarpPactItem::tooltip);
    }

    private static void tooltip(ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof WarpPactItem) {
            event.getToolTip().add(Component.translatable("item.forsakenmagic.warp_pact.desc").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Leaving the End makes a new player too, and only death breaks a pact early. */
    private static void onClone(PlayerEvent.Clone event) {
        CompoundTag old = event.getOriginal().getPersistentData();
        if (!event.isWasDeath() && old.contains(TAG)) {
            event.getEntity().getPersistentData().put(TAG, old.get(TAG).copy());
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!FMCompat.enabled("witchery")) {
            return InteractionResultHolder.pass(stack);
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.success(stack);
        }
        if (active(sp)) {
            sp.displayClientMessage(Component.translatable("message.forsakenmagic.warp_pact.already"), true);
            return InteractionResultHolder.fail(stack);
        }
        IPlayerWarp warp = WarpHelper.getWarp(sp);
        if (warp == null) {
            return InteractionResultHolder.fail(stack);
        }
        CompoundTag pact = new CompoundTag();
        pact.putLong("End", level.getGameTime() + Math.max(1, (long) FMTuning.get("warp_pact.duration_ticks")));
        for (WarpType type : TYPES) {
            pact.putInt(type.name(), warp.get(type));
        }
        sp.getPersistentData().put(TAG, pact);
        level.playSound(null, sp.blockPosition(), SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.5F, 0.6F);
        sp.displayClientMessage(Component.translatable("message.forsakenmagic.warp_pact.signed"), true);
        stack.consume(1, sp);
        return InteractionResultHolder.consume(stack);
    }

    private static boolean active(Player player) {
        return player.getPersistentData().contains(TAG);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0 || !active(player)) {
            return;
        }
        CompoundTag pact = player.getPersistentData().getCompound(TAG);
        if (player.level().getGameTime() >= pact.getLong("End")) {
            player.getPersistentData().remove(TAG);
            player.displayClientMessage(Component.translatable("message.forsakenmagic.warp_pact.ended"), true);
            return;
        }
        if (!FMCompat.enabled("witchery")) {
            return;
        }
        IPlayerWarp warp = WarpHelper.getWarp(player);
        if (warp != null) {
            for (WarpType type : TYPES) {
                int held = pact.getInt(type.name());
                int now = warp.get(type);
                if (now > held) {
                    warp.reduce(type, now - held);
                } else if (now < held) {
                    pact.putInt(type.name(), now);
                }
            }
        }
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        double range = Math.max(0.0, FMTuning.get("warp_pact.hunt_range"));
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(range),
                m -> m.isAlive() && m.getType().is(HUNTERS))) {
            if (mob.getTarget() == null && mob.hasLineOfSight(player)) {
                mob.setTarget(player);
            }
        }
    }
}
