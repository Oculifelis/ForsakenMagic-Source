package com.forsakenmagic.compat;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.wand.FuelCore;
import com.forsakenmagic.wand.PartRules;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Witchery links (new, 0.17). Witchery is only on the run classpath, so its items and data components are found by id.
 * Everything here is quiet without Witchery.
 * <ul>
 *   <li>Taglock Hex (spell modifier) reads the taglock in the caster's off hand: {@link #taglockTarget}.</li>
 *   <li>Rite of Sins: Witchery rituals (data/forsakenmagic/recipe/ritual) turn a poppet and a vice shard into a sin
 *       poppet, a {@code witchery:poppet} carrying {@link #SIN_KEY} in its custom data. A sin poppet anywhere in a
 *       player's inventory takes the next hit whose damage type is in {@code #forsakenmagic:sin_ward/<sin>}, then is
 *       used up.</li>
 *   <li>Brew fuel: the rowan, alder and hawthorn rods drink one item from {@code #forsakenmagic:core_fuel/witch_brew}
 *       (Witchery's infused brews) when a primal runs low: {@link #brewRefill}.</li>
 *   <li>Altar power and the Wrath Cage altar augment are plain Witchery data (data/forsakenmagic/nature and
 *       data/forsakenmagic/altar_augments).</li>
 * </ul>
 */
public final class WitcheryCompat {
    public static final String MODID = "witchery";
    /** The custom data key naming a sin poppet's vice. */
    public static final String SIN_KEY = "forsakenmagic_sin_ward";

    private static final ResourceLocation TAGLOCK = ResourceLocation.fromNamespaceAndPath(MODID, "taglock");
    private static final ResourceLocation POPPET = ResourceLocation.fromNamespaceAndPath(MODID, "poppet");
    private static final ResourceLocation ENTITY_UUID = ResourceLocation.fromNamespaceAndPath(MODID, "entity_uuid");
    private static final ResourceLocation EXPIRED = ResourceLocation.fromNamespaceAndPath(MODID, "expired_taglock");
    private static final TagKey<Item> BREWS = TagKey.create(Registries.ITEM, ForsakenMagic.id("core_fuel/witch_brew"));

    private WitcheryCompat() {
    }

    public static boolean loaded() {
        return FMCompat.enabled(MODID);
    }

    public static void register() {
        if (!loaded()) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, WitcheryCompat::onIncomingDamage);
    }

    /** The living creature or player a filled, unexpired taglock is bound to, when it is loaded in {@code level}. */
    public static LivingEntity taglockTarget(ServerLevel level, ItemStack stack) {
        if (stack.isEmpty() || !TAGLOCK.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                || Boolean.TRUE.equals(component(stack, EXPIRED)) || !(component(stack, ENTITY_UUID) instanceof String raw)) {
            return null;
        }
        UUID uuid;
        try {
            uuid = UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
        Entity entity = level.getEntity(uuid);
        return entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    private static Object component(ItemStack stack, ResourceLocation id) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
        return type == null ? null : stack.get(type);
    }

    /** The vice a sin poppet wards against, or null when the stack is not one. */
    public static String sinWard(ItemStack stack) {
        if (stack.isEmpty() || !POPPET.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            return null;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        String sin = data.copyTag().getString(SIN_KEY);
        return sin.isEmpty() ? null : sin;
    }

    private record Grace(TagKey<DamageType> kinds, long until) {
    }

    /** A spent ward keeps stopping its own kind of damage for half a second, so fire uses one per hit and not one per tick. */
    private static final Map<Player, Grace> GRACE = new WeakHashMap<>();
    private static final int GRACE_TICKS = 10;

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        Grace grace = GRACE.get(player);
        if (grace != null && level.getGameTime() < grace.until() && event.getSource().is(grace.kinds())) {
            event.setCanceled(true);
            return;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            String sin = sinWard(stack);
            if (sin == null) {
                continue;
            }
            TagKey<DamageType> kinds = TagKey.create(Registries.DAMAGE_TYPE, ForsakenMagic.id("sin_ward/" + sin));
            if (!event.getSource().is(kinds)) {
                continue;
            }
            event.setCanceled(true);
            GRACE.put(player, new Grace(kinds, level.getGameTime() + GRACE_TICKS));
            Component name = stack.getHoverName().copy();
            stack.shrink(1);
            level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(0.5), player.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
            level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY(0.8), player.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WOOL_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
            player.displayClientMessage(Component.translatable("message.forsakenmagic.sin_ward.used",
                    name), true);
            return;
        }
    }

    /**
     * Brew fuel for the Witchery rods: every {@code witch_brew.interval_ticks}, if any primal is under
     * {@code witch_brew.fill} of capacity, one brew from {@code #forsakenmagic:core_fuel/witch_brew} is used up and each
     * such primal gains {@code witch_brew.vis_per_item} vis (never past that share). Creative players use nothing up.
     */
    public static void brewRefill(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get("witch_brew.interval_ticks") != 0) {
            return;
        }
        int ceiling = (int) (WandVisHelper.getMaxVis(wand) * FMTuning.get("witch_brew.fill"));
        boolean low = false;
        for (ResourceKey<IAspect> primal : TTAspects.PRIMALS) {
            low |= WandVisHelper.getVis(wand, primal) < ceiling;
        }
        if (!low || !(player.getAbilities().instabuild || FuelCore.takeOne(player, BREWS))) {
            return;
        }
        int gain = (int) FMTuning.get("witch_brew.vis_per_item");
        for (ResourceKey<IAspect> primal : TTAspects.PRIMALS) {
            int room = ceiling - WandVisHelper.getVis(wand, primal);
            if (room > 0) {
                WandVisHelper.addRealVis(wand, primal, Math.min(gain * 100, room), true);
            }
        }
    }

    /** The Witchery rods' update: their own one-primal trickle, then brew fuel. */
    public static void witchRodUpdate(ItemStack wand, Player player) {
        PartRules.passive(wand, player);
        brewRefill(wand, player);
    }
}
