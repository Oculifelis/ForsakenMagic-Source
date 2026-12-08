package com.forsakenmagic.block;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Sin totem poles (new, 0.17, with Malum): a totem block carved with a sin, touching a Wrath Cage or Sin Censer of the
 * same sin, gives that machine a small boost ({@code sin_totem.*} tuning). Which blocks count as carved with a sin is the
 * block tag {@code forsakenmagic:sin_totems/<sin>}, so packs decide it.
 */
public final class SinTotems {
    private static final TagKey<Block>[] TAGS = tags();

    private SinTotems() {
    }

    @SuppressWarnings("unchecked")
    private static TagKey<Block>[] tags() {
        TagKey<Block>[] out = new TagKey[SinCenser.SINS.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = TagKey.create(Registries.BLOCK, ForsakenMagic.id("sin_totems/" + SinCenser.SINS[i]));
        }
        return out;
    }

    public static TagKey<Block> tag(int sin) {
        return TAGS[sin];
    }

    /** True when a block on any of the six sides of {@code pos} is a totem carved with {@code sin}. */
    public static boolean touching(Level level, BlockPos pos, int sin) {
        if (sin < 0 || sin >= TAGS.length) {
            return false;
        }
        for (Direction d : Direction.values()) {
            BlockPos at = pos.relative(d);
            if (level.isLoaded(at) && level.getBlockState(at).is(TAGS[sin])) {
                return true;
            }
        }
        return false;
    }

    /** The sin an aspect stands for, or -1. */
    public static int sinOf(ResourceKey<IAspect> aspect) {
        for (int i = 0; i < SinCenser.SINS.length; i++) {
            if (SinCenser.aspect(i).equals(aspect)) {
                return i;
            }
        }
        return -1;
    }

    /** Sin Censer: how much longer a crystal burns beside a matching totem (0.1 is 10% longer). */
    static double censerBoost() {
        return Math.max(0, FMTuning.get("sin_totem.censer_boost"));
    }

    /** Wrath Cage: how much shorter the wait between spawns is beside a matching totem (0.1 is 10% shorter). */
    static double cageBoost() {
        return Math.min(0.9, Math.max(0, FMTuning.get("sin_totem.cage_boost")));
    }
}
