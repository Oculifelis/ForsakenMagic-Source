package com.forsakenmagic.compat.botania_revived;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import velrondevs.botania.api.block_entity.FunctionalFlowerBlockEntity;
import velrondevs.botania.api.block_entity.RadiusDescriptor;

/**
 * FM SubTileEuclidaisy: every 400 ticks with a full 9000 mana it drops two essentia crystals, auram four times in ten,
 * otherwise any aspect at all. Crystals stand in for wisp essence. A redstone signal stops it.
 */
public final class EuclidaisyBlockEntity extends FunctionalFlowerBlockEntity {
    private int ticks;

    public EuclidaisyBlockEntity(BlockPos pos, BlockState state) {
        super(BotaniaContent.EUCLIDAISY_BE.get(), pos, state);
    }

    @Override
    public void tickFlower() {
        if (!com.forsakenmagic.compat.BotaniaCompat.loaded()) {
            return;
        }
        super.tickFlower();
        ticks++;
        if (level == null || level.isClientSide() || redstoneSignal > 0) {
            return;
        }
        int cost = getMaxMana();
        if (getMana() < cost || ticks % (int) FMTuning.get("euclidaisy.interval_ticks") != 0) {
            return;
        }
        Holder<IAspect> aspect = null;
        if (level.random.nextDouble() >= FMTuning.get("euclidaisy.auram_chance")) {
            aspect = level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY).getRandom(level.random)
                    .<Holder<IAspect>>map(h -> h).orElse(null);
        }
        if (aspect == null) {
            aspect = Aspects.resolve(level, TTAspects.AURAM);
        }
        ItemStack crystals = EssentiaCrystalAccess.create(aspect, (int) FMTuning.get("euclidaisy.crystals"));
        BlockPos pos = getEffectivePos();
        ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, crystals);
        drop.setPickUpDelay(10);
        level.addFreshEntity(drop);
        addMana(-cost);
        setChanged();
    }

    @Override
    public int getMaxMana() {
        return (int) FMTuning.get("euclidaisy.mana_cost");
    }

    @Override
    public int getColor() {
        return 0xFF8CFF;
    }

    @Override
    public RadiusDescriptor getRadius() {
        return RadiusDescriptor.Rectangle.square(getEffectivePos(), 0);
    }
}
