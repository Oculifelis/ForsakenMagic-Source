package com.forsakenmagic.compat;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.block.WrathCageBlockEntity;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.item.MobCrystalItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.RegistryManager;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import javax.annotation.Nullable;

/**
 * Thaumaturgic Tinkerer necromancy links (new, 0.17). Everything goes through Tinkerer's ids at run time, so Forsaken
 * Magic needs none of its classes:
 * <ul>
 *   <li>a filled Mob Crystal used on the Tablet of Necromancy (summon_tablet) breaks into the three soul aspects of its
 *   mob's {@code thaumaturgictinkerer:mob_aspects} entry and goes blank;</li>
 *   <li>a Soul Mould used on a Wrath Cage takes the caged mob as its pattern;</li>
 *   <li>a plain or condensed soul aspect of a kind in the caged mob's entry adds spawns to the cage.</li>
 * </ul>
 */
public final class TinkererCompat {
    public static final String MODID = "thaumaturgictinkerer";

    private TinkererCompat() {
    }

    public static boolean loaded() {
        return ModList.get().isLoaded(MODID);
    }

    public static void register() {
        if (loaded()) {
            NeoForge.EVENT_BUS.addListener(TinkererCompat::onUseBlock);
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    private static boolean is(ItemStack stack, String path) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id(path));
    }

    /** The creature's three soul kinds from Tinkerer's mob_aspects data, or an empty list. */
    public static List<String> soulKinds(@Nullable EntityType<?> type) {
        if (type == null || !loaded()) {
            return List.of();
        }
        DataMapType<EntityType<?>, ?> map = RegistryManager.getDataMap(Registries.ENTITY_TYPE, id("mob_aspects"));
        if (map == null) {
            return List.of();
        }
        Object data = type.builtInRegistryHolder().getData(map);
        List<String> kinds = new ArrayList<>();
        if (data instanceof List<?> list) {
            for (Object kind : list) {
                kinds.add(String.valueOf(kind));
            }
        }
        return kinds;
    }

    /** A Tinkerer soul aspect: its kind, and grade 0 plain, 1 condensed, 2 infused. */
    public record Soul(String kind, int grade) {
    }

    @Nullable
    public static Soul soul(ItemStack stack) {
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!MODID.equals(key.getNamespace()) || !key.getPath().startsWith("soul_aspect_")) {
            return null;
        }
        String rest = key.getPath().substring("soul_aspect_".length());
        if (rest.endsWith("_infused")) {
            return new Soul(rest.substring(0, rest.length() - "_infused".length()), 2);
        }
        if (rest.endsWith("_condensed")) {
            return new Soul(rest.substring(0, rest.length() - "_condensed".length()), 1);
        }
        return new Soul(rest, 0);
    }

    private static Component kindName(String kind) {
        return Component.translatable("soul_kind.thaumaturgictinkerer." + kind);
    }

    /** Filled Mob Crystal on the Tablet of Necromancy: three soul aspects back, the crystal blank. */
    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        Level level = event.getLevel();
        if (!stack.is(FMRegistry.MOB_CRYSTAL.get())
                || !BuiltInRegistries.BLOCK.getKey(level.getBlockState(event.getPos()).getBlock()).equals(id("summon_tablet"))) {
            return;
        }
        var type = MobCrystalItem.mob(stack);
        if (type.isEmpty()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Player player = event.getEntity();
        if (level.isClientSide()) {
            return;
        }
        List<String> kinds = soulKinds(type.get());
        List<ItemStack> souls = new ArrayList<>();
        for (String kind : kinds) {
            BuiltInRegistries.ITEM.getOptional(id("soul_aspect_" + kind)).ifPresent(item -> souls.add(new ItemStack(item)));
        }
        if (kinds.size() != 3 || souls.size() != 3) {
            player.displayClientMessage(Component.translatable("message.forsakenmagic.tinkerer.no_souls",
                    MobCrystalItem.mobName(type.get(), MobCrystalItem.isTainted(stack))), true);
            return;
        }
        ItemStack blank = new ItemStack(stack.getItem());
        stack.shrink(1);
        give(player, event.getHand(), blank);
        for (ItemStack soul : souls) {
            player.getInventory().placeItemBackInInventory(soul);
        }
        BlockPos pos = event.getPos();
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.6F);
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
        }
    }

    private static void give(Player player, InteractionHand hand, ItemStack stack) {
        if (player.getItemInHand(hand).isEmpty()) {
            player.setItemInHand(hand, stack);
        } else {
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    /**
     * A Tinkerer item used on a Wrath Cage. Returns null when the item is not one of Tinkerer's, true when it was used
     * and false when the cage refused it.
     */
    @SuppressWarnings("unchecked")
    @Nullable
    public static Boolean useOnCage(ItemStack stack, Level level, BlockPos pos, Player player, WrathCageBlockEntity cage) {
        if (!loaded()) {
            return null;
        }
        EntityType<?> mob = cage.type();
        if (is(stack, "soul_mould")) {
            var component = BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(id("soul_pattern"));
            if (mob == null || component.isEmpty()) {
                return false;
            }
            if (!level.isClientSide()) {
                stack.set((DataComponentType<EntityType<?>>) component.get(), mob);
                player.displayClientMessage(Component.translatable("message.thaumaturgictinkerer.soul_mould.set", mob.getDescription()), true);
            }
            return true;
        }
        Soul soul = soul(stack);
        if (soul == null) {
            return null;
        }
        if (level.isClientSide()) {
            return true;
        }
        if (soul.grade() == 2 || mob == null || !soulKinds(mob).contains(soul.kind())) {
            player.displayClientMessage(Component.translatable("message.forsakenmagic.wrath_cage.soul_refused", kindName(soul.kind())), true);
            return false;
        }
        int spawns = (int) FMTuning.get(soul.grade() == 0 ? "tinkerer.soul_spawns" : "tinkerer.condensed_soul_spawns");
        if (!cage.addSpawns(spawns, (int) FMTuning.get("tinkerer.cage_max_spawns"))) {
            player.displayClientMessage(Component.translatable("message.forsakenmagic.wrath_cage.soul_full"), true);
            return false;
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.9F);
        player.displayClientMessage(cage.status(), true);
        return true;
    }
}
