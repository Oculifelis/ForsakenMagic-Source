package com.forsakenmagic.event;

import com.forsakenmagic.compat.FMCompat;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeAccess;
import com.leclowndu93150.thaumaturge.compat.curio.ThaumaturgeCuriosCompat;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * FM's worn items and the Hellfire wand trigger. The Ring of Nutrition (Curios ring) adds a second helping to every
 * meal; the Sub Collar (Curios necklace) turns its wearer's pain into vis and feeds it to wands in their hotbar. Both
 * need Curios, as FM needed Baubles. Hellfire: a focusless wand used on the top of netherrack or obsidian lights a fire
 * for {@code hellfire.ignis_cost} ignis, once the Hellfire research is done (FM WandOverlord).
 */
public final class FMCurioEvents {
    public static final TagKey<Block> HELLFIRE_KINDLING = TagKey.create(Registries.BLOCK, ForsakenMagic.id("hellfire_kindling"));
    private static final boolean CURIOS = FMCompat.enabled("curios");

    private FMCurioEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(FMCurioEvents::onEat);
        // Last, once every other mod had its say, and while the wearer still has the health the blow takes.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, FMCurioEvents::onHurt);
        NeoForge.EVENT_BUS.addListener(FMCurioEvents::onTick);
        NeoForge.EVENT_BUS.addListener(FMCurioEvents::onUseBlock);
    }

    private static boolean wearing(Player player, Item item) {
        return CURIOS && ThaumaturgeCuriosCompat.isCurioEquipped(player, item);
    }

    private static ItemStack worn(Player player, Item item) {
        return CURIOS ? ThaumaturgeCuriosCompat.findCurio(player, s -> s.is(item)) : ItemStack.EMPTY;
    }

    /** FM onEat: food eaten while wearing a Ring of Nutrition gives 2 more hunger and 2.0 more saturation. */
    private static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()
                && event.getItem().has(net.minecraft.core.component.DataComponents.FOOD) && wearing(player, FMRegistry.RING_NUTRITION.get())) {
            player.getFoodData().eat(2, 2.0F);
        }
    }

    /** Three doses for each whole half-heart of the blow, never more than the wearer has health, and three for a riding crop. */
    public static int doses(float blow, float health, boolean crop) {
        return 3 * (int) Math.max(0, Math.min(blow, health)) + (crop ? 3 : 0);
    }

    /**
     * FM onGetHurt: three doses of vis (random primals) per whole half-heart of the blow, before armor and never more
     * than the health left, three more from a riding crop. FM's dose went
     * through the TC4 amulet's addVis, which counts whole vis, so a dose is {@code sub_collar.centivis_per_dose} = 100.
     */
    private static void onHurt(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide() || event.getNewDamage() <= 0) {
            return;
        }
        ItemStack collar = worn(player, FMRegistry.SUB_COLLAR.get());
        if (collar.isEmpty()) {
            return;
        }
        boolean struck = event.getSource().getEntity() instanceof Player dom && dom != player;
        boolean crop = struck && ((Player) event.getSource().getEntity()).getMainHandItem().is(FMRegistry.RIDING_CROP.get());
        int doses = doses(event.getOriginalDamage(), player.getHealth(), crop);
        if (struck) {
            FMEvents.lustCrystal(player, crop ? "lust.collar_crop_chance" : "lust.collar_chance");
        }
        int scale = (int) FMTuning.get("sub_collar.centivis_per_dose");
        int cap = (int) FMTuning.get("sub_collar.capacity") * 100;
        // However much health a wearer has, an empty collar holds no more doses than this.
        doses = (int) Math.min(doses, (long) TTAspects.PRIMALS.size() * ((cap + scale - 1L) / scale));
        Map<ResourceKey<IAspect>, Integer> vis = new HashMap<>(collar.getOrDefault(FMComponents.COLLAR_VIS.get(), Map.of()));
        RandomSource rand = player.getRandom();
        List<ResourceKey<IAspect>> primals = TTAspects.PRIMALS;
        for (int i = 0; i < doses; i++) {
            vis.merge(primals.get(rand.nextInt(primals.size())), Math.min(cap, scale), (a, b) -> (int) Math.min(cap, (long) a + b));
        }
        collar.set(FMComponents.COLLAR_VIS.get(), Map.copyOf(vis));
    }

    /**
     * The collar tops up hotbar wands from what it holds, up to one whole vis of each primal a second. Wand vis is in
     * centivis too, so it moves across one for one (FM's amulet behaved like a TC4 vis amulet).
     */
    private static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 20 != 0) {
            return;
        }
        ItemStack collar = worn(player, FMRegistry.SUB_COLLAR.get());
        if (collar.isEmpty()) {
            return;
        }
        Map<ResourceKey<IAspect>, Integer> vis = collar.getOrDefault(FMComponents.COLLAR_VIS.get(), Map.of());
        Map<ResourceKey<IAspect>, Integer> next = new HashMap<>(vis);
        boolean changed = false;
        for (ResourceKey<IAspect> primal : TTAspects.PRIMALS) {
            int held = vis.getOrDefault(primal, 0);
            if (held <= 0) {
                continue;
            }
            ItemStack wand = wandWithRoom(player, primal);
            if (wand.isEmpty()) {
                continue;
            }
            int before = WandVisHelper.storedIn(wand, primal);
            WandVisHelper.topUpCentivis(wand, primal, Math.min(held, 100), true);
            int moved = WandVisHelper.storedIn(wand, primal) - before;
            if (moved > 0) {
                next.put(primal, held - moved);
                changed = true;
            }
        }
        if (changed) {
            collar.set(FMComponents.COLLAR_VIS.get(), Map.copyOf(next));
        }
    }

    /**
     * The first hotbar wand with room for at least one centivis of {@code primal}. The host's finder only offers whole
     * vis on newer Thaumaturge builds, so a wand short by less than one vis would never be topped up. Same items as the
     * host's finder: anything that is an ItemWand, staves and subclasses included.
     */
    private static ItemStack wandWithRoom(Player player, ResourceKey<IAspect> primal) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (hasRoom(stack, primal)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** True for a wand that would take one more centivis of {@code primal} (the simulated top-up leaves nothing over). */
    public static boolean hasRoom(ItemStack stack, ResourceKey<IAspect> primal) {
        return stack.getItem() instanceof ItemWand && WandVisHelper.topUpCentivis(stack, primal, 1, false) == 0;
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        ItemStack wand = event.getItemStack();
        BlockPos pos = event.getPos();
        if (level.isClientSide() || player instanceof FakePlayer || event.getHand() != InteractionHand.MAIN_HAND
                || event.getFace() != Direction.UP || !wand.has(TTDataComponents.WAND_PARTS.get())
                || wand.has(TTDataComponents.SOCKETED_FOCUS.get()) || !level.getBlockState(pos).is(HELLFIRE_KINDLING)) {
            return;
        }
        BlockPos above = pos.above();
        var knowledge = KnowledgeAccess.of(player);
        if (!level.isEmptyBlock(above) || !player.mayUseItemAt(above, Direction.UP, wand)
                || knowledge == null || !knowledge.isResearchComplete(ForsakenMagic.id("hellfire"))) {
            return;
        }
        if (!WandVisHelper.drainOne(wand, player, TTAspects.IGNIS, (int) FMTuning.get("hellfire.ignis_cost"), false)) {
            return;
        }
        level.playSound(null, above, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.4F + 0.8F);
        level.setBlockAndUpdate(above, BaseFireBlock.getState(level, above));
        player.swing(InteractionHand.MAIN_HAND, true);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
