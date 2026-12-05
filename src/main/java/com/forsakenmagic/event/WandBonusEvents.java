package com.forsakenmagic.event;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.forsakenmagic.wand.PartRules;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTAttributes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Compat wand parts whose effect depends on where and how they are used (new, 0.10.0).
 *
 * <p>Situational caps: Thaumaturge caps have fixed cost multipliers, so these caps are plain (every cost as gold caps)
 * and, while the wand is in hand and their condition holds, add a transient modifier to Thaumaturge's vis discount
 * attribute, the one goggles and the Vis Exhaust effects use. Utherium is cheaper underground, voidic crystal over the
 * void, zanite the emptier the wand (zanite tools in the Aether work better the more worn they are), arsonist metal
 * while burning or in the Nether, lunatic crystal under the night sky (most at full moon), shadow crystal in the dark.
 *
 * <p>Phase 9 caps (0.11.0): cincinnasite in bright light, terminite the lower your health, thallasium in water or rain,
 * luminous crystal with Luck, sunstone by day under open sky.
 *
 * <p>Cores fed by events rather than by ticking: the golden beech core takes a share of the experience its holder gains,
 * the jellyshroom core turns falls into vis and softens them, the dreadwood core feeds on undead kills and the nebulous
 * core on teleports. Each works from anywhere in the hotbar or the off hand.
 */
public final class WandBonusEvents {
    private static final Identifier CAP_BONUS = ForsakenMagic.id("cap_bonus");

    private WandBonusEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onTick);
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onXp);
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onFall);
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onKill);
        NeoForge.EVENT_BUS.addListener(WandBonusEvents::onTeleport);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 10 != 0) {
            return;
        }
        AttributeInstance discount = player.getAttribute(TTAttributes.VIS_DISCOUNT);
        if (discount == null) {
            return;
        }
        ItemStack wand = player.getMainHandItem().getItem() instanceof ItemWand ? player.getMainHandItem()
                : player.getOffhandItem().getItem() instanceof ItemWand ? player.getOffhandItem() : ItemStack.EMPTY;
        double bonus = wand.isEmpty() ? 0 : bonus(player, wand);
        if (bonus > 0) {
            discount.addOrUpdateTransientModifier(new AttributeModifier(CAP_BONUS, bonus, AttributeModifier.Operation.ADD_VALUE));
        } else if (discount.hasModifier(CAP_BONUS)) {
            discount.removeModifier(CAP_BONUS);
        }
    }

    /** The extra vis discount, in percent, this wand's caps give right now. */
    private static double bonus(Player player, ItemStack wand) {
        WandCap cap = WandVisHelper.partsOf(wand).cap();
        Level level = player.level();
        BlockPos pos = player.blockPosition();
        if (cap == FMRegistry.CAP_UTHERIUM.get()) {
            boolean underground = inMod(level, "undergarden") || pos.getY() < level.getSeaLevel() && !level.canSeeSky(pos);
            return underground ? FMTuning.get("utherium_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_VOIDIC.get()) {
            return inMod(level, "voidscape") || overVoid(level, pos) ? FMTuning.get("voidic_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_ZANITE.get()) {
            int max = WandVisHelper.capacityOf(wand);
            if (max <= 0) {
                return 0;
            }
            var aspects = PartRules.cap(cap).chargeAspects();
            if (aspects.isEmpty()) return 0;
            double held = 0;
            for (ResourceKey<IAspect> primal : aspects) {
                held += Math.min(max, WandVisHelper.storedIn(wand, primal));
            }
            return FMTuning.get("zanite_cap.max_discount") * (1 - held / ((double) max * aspects.size()));
        }
        if (cap == FMRegistry.CAP_ARSONIST.get()) {
            boolean burning = player.isOnFire() || player.isInLava() || level.dimension() == Level.NETHER;
            return burning ? FMTuning.get("arsonist_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_LUNATIC.get()) {
            if (!(level instanceof ServerLevel server) || !level.isDarkOutside() || !level.canSeeSky(pos)) {
                return 0;
            }
            return FMTuning.get("lunatic_cap.discount") + FMTuning.get("lunatic_cap.full_moon_bonus") * server.getMoonBrightness(pos);
        }
        if (cap == FMRegistry.CAP_CINCINNASITE.get()) {
            return level.getMaxLocalRawBrightness(pos) >= FMTuning.get("cincinnasite_cap.min_light")
                    ? FMTuning.get("cincinnasite_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_TERMINITE.get()) {
            return FMTuning.get("terminite_cap.max_discount") * (1 - player.getHealth() / player.getMaxHealth());
        }
        if (cap == FMRegistry.CAP_THALLASIUM.get()) {
            return player.isInWaterOrRain() ? FMTuning.get("thallasium_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_LUMINOUS.get()) {
            return Math.min(FMTuning.get("luminous_cap.max_discount"),
                    Math.max(0, player.getAttributeValue(Attributes.LUCK)) * FMTuning.get("luminous_cap.per_luck"));
        }
        if (cap == FMRegistry.CAP_SUNSTONE.get()) {
            return level.isBrightOutside() && level.canSeeSky(pos) ? FMTuning.get("sunstone_cap.discount") : 0;
        }
        if (cap == FMRegistry.CAP_SHADOW.get()) {
            return level.getMaxLocalRawBrightness(pos) <= FMTuning.get("shadow_cap.max_light") ? FMTuning.get("shadow_cap.discount") : 0;
        }
        return 0;
    }

    private static boolean inMod(Level level, String modid) {
        return level.dimension().identifier().getNamespace().equals(modid);
    }

    /** Near the bottom of the world, or with nothing at all between the player and it. */
    private static boolean overVoid(Level level, BlockPos pos) {
        int bottom = level.getMinY();
        if (pos.getY() < bottom + FMTuning.get("voidic_cap.bottom_margin")) {
            return true;
        }
        BlockPos.MutableBlockPos at = pos.mutable();
        for (int y = pos.getY() - 1; y >= bottom; y--) {
            if (!level.getBlockState(at.setY(y)).isAir()) {
                return false;
            }
        }
        return true;
    }

    /** Golden beech: part of every experience gain goes into the lowest primals of a golden beech wand in the hotbar. */
    private static void onXp(PlayerXpEvent.XpChange event) {
        Player player = event.getEntity();
        int amount = event.getAmount();
        if (amount <= 0 || player.level().isClientSide()) {
            return;
        }
        ItemStack wand = goldenBeechWand(player);
        if (wand.isEmpty()) {
            return;
        }
        double share = amount * FMTuning.get("golden_beech_core.xp_share");
        int taken = (int) share + (player.getRandom().nextDouble() < share - (int) share ? 1 : 0);
        int visPerXp = (int) FMTuning.get("golden_beech_core.vis_per_xp");
        if (taken <= 0 || visPerXp <= 0) {
            return;
        }
        int max = WandVisHelper.capacityOf(wand);
        int given = 0;
        for (int i = 0; i < taken * visPerXp; i++) {
            ResourceKey<IAspect> lowest = null;
            for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
                if (lowest == null || WandVisHelper.storedIn(wand, primal) < WandVisHelper.storedIn(wand, lowest)) {
                    lowest = primal;
                }
            }
            if (lowest == null || WandVisHelper.storedIn(wand, lowest) >= max) {
                break;
            }
            WandVisHelper.topUp(wand, lowest, 1, true);
            given++;
        }
        if (given > 0) {
            int spent = Math.min(taken, (given + visPerXp - 1) / visPerXp);
            event.setAmount(amount - spent);
        }
    }

    private static ItemStack goldenBeechWand(Player player) {
        return wandWith(player, FMRegistry.ROD_GOLDEN_BEECH.get());
    }

    /** A wand with this rod in the off hand or the hotbar. */
    private static ItemStack wandWith(Player player, WandRod rod) {
        Inventory inventory = player.getInventory();
        for (int slot = -1; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack stack = slot < 0 ? player.getOffhandItem() : inventory.getItem(slot);
            if (stack.getItem() instanceof ItemWand && WandVisHelper.partsOf(stack).rod() == rod) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Up to {@code amount} vis to every primal, never past capacity. */
    private static void fillAll(ItemStack wand, int amount) {
        int max = WandVisHelper.capacityOf(wand);
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            int room = max - WandVisHelper.storedIn(wand, primal);
            if (room > 0 && amount > 0) {
                WandVisHelper.topUpCentivis(wand, primal, Math.min(amount * 100, room), true);
            }
        }
    }

    /** Jellyshroom: a fall is softened and turned into vis. */
    private static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide() || event.getDistance() < 3) {
            return;
        }
        ItemStack wand = wandWith(player, FMRegistry.ROD_JELLYSHROOM.get());
        if (wand.isEmpty()) {
            return;
        }
        event.setDamageMultiplier(event.getDamageMultiplier() * (float) (1 - FMTuning.get("jellyshroom_core.cushion")));
        fillAll(wand, (int) Math.min(FMTuning.get("jellyshroom_core.max_vis"),
                event.getDistance() / FMTuning.get("jellyshroom_core.blocks_per_vis")));
    }

    /** Dreadwood: every undead its holder kills feeds it. */
    private static void onKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof Player player) || player.level().isClientSide()
                || !event.getEntity().is(EntityTypeTags.UNDEAD)) {
            return;
        }
        ItemStack wand = wandWith(player, FMRegistry.ROD_DREADWOOD.get());
        if (!wand.isEmpty()) {
            fillAll(wand, (int) FMTuning.get("dreadwood_core.vis_per_kill"));
        }
    }

    /** Nebulous: every teleport feeds it, by distance (commands do not count). */
    private static void onTeleport(EntityTeleportEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()
                || event instanceof EntityTeleportEvent.TeleportCommand || event instanceof EntityTeleportEvent.SpreadPlayersCommand) {
            return;
        }
        ItemStack wand = wandWith(player, FMRegistry.ROD_NEBULOUS.get());
        if (!wand.isEmpty()) {
            fillAll(wand, (int) Math.min(FMTuning.get("nebulous_core.max_vis"),
                    event.getPrev().distanceTo(event.getTarget()) / FMTuning.get("nebulous_core.blocks_per_vis")));
        }
    }
}
