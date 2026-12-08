package com.forsakenmagic.compat.botania_revived;

import com.forsakenmagic.compat.ExoflameHeated;
import com.forsakenmagic.compatmixin.AdvancedFurnaceAccess;
import com.leclowndu93150.thaumaturge.api.aspect.AspectIndexAccess;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.essentia.advancedfurnace.BlockEntityAdvancedAlchemicalFurnace;
import com.leclowndu93150.thaumaturge.content.essentia.smeltery.BlockEntitySmelter;
import com.leclowndu93150.thaumaturge.content.essentia.thaumatorium.BlockEntityThaumatorium;
import com.leclowndu93150.thaumaturge.registry.TTBlockEntities;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import velrondevs.botania.api.block.ExoflameHeatable;
import velrondevs.botania.api.BotaniaCapabilities;

/**
 * Lets a Botania Exoflame heat Thaumaturge's machines, as it heats a vanilla furnace: within its usual range it pays 300
 * mana for each boost.
 * <ul>
 * <li>Alchemical Smeltery (basic, thaumium, void and the heart smelters share one block entity): 200 ticks of burn, and
 * faster cooking. Its fuel and cook counters are public fields.</li>
 * <li>Crucible and Thaumatorium: 200 ticks during which the Exoflame counts as the heat source below them
 * ({@code CrucibleExoflameMixin}, {@code ThaumatoriumExoflameMixin}).</li>
 * <li>Advanced Alchemical Furnace: 100 heat into its heat store when the store is too low for the item inside, and a
 * shorter cycle cooldown ({@code AdvancedFurnaceAccess}).</li>
 * </ul>
 * When a mixin did not apply, that machine reports nothing to smelt, so no mana is spent on it.
 */
public final class SmelterExoflame implements ExoflameHeatable {
    /** Matches the smeltery's own MAX_ESSENTIA and the Exoflame's furnace boost. */
    private static final int MAX_ESSENTIA = 256;
    private static final int BURN_BOOST = 200;

    private final BlockEntitySmelter smelter;

    private SmelterExoflame(BlockEntitySmelter smelter) {
        this.smelter = smelter;
    }

    public static void register(IEventBus bus) {
        bus.addListener((RegisterCapabilitiesEvent e) -> {
            var lookup = BotaniaCapabilities.EXOFLAME_HEATABLE;
            e.registerBlockEntity(lookup, TTBlockEntities.SMELTER.get(), (be, ctx) -> new SmelterExoflame(be));
            e.registerBlockEntity(lookup, TTBlockEntities.CRUCIBLE.get(), (be, ctx) -> new Heated(be) {
                @Override
                boolean working() {
                    return be.getTank().getFluidAmount() > 0;
                }
            });
            e.registerBlockEntity(lookup, TTBlockEntities.THAUMATORIUM.get(), (be, ctx) -> new Heated(be) {
                @Override
                boolean working() {
                    return !be.queue().isEmpty() && !be.catalystStack().isEmpty();
                }
            });
            e.registerBlockEntity(lookup, TTBlockEntities.ADVANCED_ALCHEMICAL_FURNACE.get(), (be, ctx) -> new Furnace(be));
        });
    }

    /** Same test as the smeltery's own: an input with aspects that still fit in its essentia store. */
    @Override
    public boolean canSmelt() {
        ItemStack input = smelter.itemSlots().getStackInSlot(0);
        if (input.isEmpty()) {
            return false;
        }
        int points = AspectIndexAccess.of(input).totalAmount();
        return points > 0 && points <= MAX_ESSENTIA - smelter.vis;
    }

    @Override
    public int getBurnTime() {
        return smelter.fuelRemaining;
    }

    @Override
    public void boostBurnTime() {
        smelter.fuelRemaining += BURN_BOOST;
        smelter.fuelCapacity = Math.max(smelter.fuelCapacity, smelter.fuelRemaining);
        smelter.setChanged();
    }

    /** One extra tick of cooking, stopping one short of done so the smeltery's own tick finishes the item. */
    @Override
    public void boostCookTime() {
        if (smelter.cookTarget > 0 && smelter.cookElapsed < smelter.cookTarget - 1) {
            smelter.cookElapsed++;
            smelter.setChanged();
        }
    }

    /** Crucible and Thaumatorium: the Exoflame stands in for the heat source under them while it is paid. */
    private abstract static class Heated implements ExoflameHeatable {
        private final BlockEntity machine;

        Heated(BlockEntity machine) {
            this.machine = machine;
        }

        /** True while the machine has something to heat (water in the crucible, a queued recipe and a catalyst). */
        abstract boolean working();

        @Override
        public boolean canSmelt() {
            return ExoflameHeated.supported(machine) && working();
        }

        @Override
        public int getBurnTime() {
            return ExoflameHeated.remaining(machine);
        }

        @Override
        public void boostBurnTime() {
            ExoflameHeated.extend(machine);
        }

        /** Neither machine has a cook timer to speed. */
        @Override
        public void boostCookTime() {
        }
    }

    /** Advanced Alchemical Furnace: heat into its heat store, which otherwise fills from ignis vis. */
    private static final class Furnace implements ExoflameHeatable {
        private final BlockEntityAdvancedAlchemicalFurnace furnace;

        Furnace(BlockEntityAdvancedAlchemicalFurnace furnace) {
            this.furnace = furnace;
        }

        @Override
        public boolean canSmelt() {
            return ((Object) furnace) instanceof AdvancedFurnaceAccess && furnace.isAssembled() && furnace.inputCost() > 0;
        }

        /** Reads as burning while the store already pays for the item inside (or is too full to take a boost). */
        @Override
        public int getBurnTime() {
            int need = Math.min(furnace.inputCost() * BlockEntityAdvancedAlchemicalFurnace.HEAT_PER_ASPECT,
                    BlockEntityAdvancedAlchemicalFurnace.MAX_POWER - BlockEntityAdvancedAlchemicalFurnace.HOT_HEAT);
            return furnace.heat() >= need ? Math.max(2, furnace.heat()) : 0;
        }

        @Override
        public void boostBurnTime() {
            if (((Object) furnace) instanceof AdvancedFurnaceAccess access) {
                access.forsakenmagic$setHeat(Math.min(BlockEntityAdvancedAlchemicalFurnace.MAX_POWER,
                        furnace.heat() + BlockEntityAdvancedAlchemicalFurnace.HOT_HEAT));
                furnace.setChanged();
            }
        }

        /** One tick off the cooldown between items, stopping at one so the furnace's own tick ends it. */
        @Override
        public void boostCookTime() {
            if (((Object) furnace) instanceof AdvancedFurnaceAccess access && access.forsakenmagic$cooldown() > 1) {
                access.forsakenmagic$setCooldown(access.forsakenmagic$cooldown() - 1);
                furnace.setChanged();
            }
        }
    }
}
