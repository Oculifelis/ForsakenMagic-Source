package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellStats;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Warp Surge: the parts after it work at {@code power_multiplier} times the power, and every cast of a spell holding it
 * gives the caster {@code temporary_warp} temporary warp.
 */
public final class WarpSurgeModifier extends AbstractModifierBehavior {
    public static final MapCodec<WarpSurgeModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(1, 10).optionalFieldOf("power_multiplier", 2.0F).forGetter(e -> e.multiplier),
            Codec.intRange(0, 100).optionalFieldOf("temporary_warp", 2).forGetter(e -> e.warp)).apply(i, WarpSurgeModifier::new));

    /** Warp is whole numbers and a held spell's pulse can owe less than one, so the rest waits for the next cast. */
    private static final Map<Player, Float> OWED = new WeakHashMap<>();

    private final float multiplier;
    private final int warp;

    public WarpSurgeModifier(float multiplier, int warp) {
        this.multiplier = multiplier;
        this.warp = warp;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.WARP_SURGE.get();
    }

    @Override
    protected SpellState modify(CastContext ctx, SpellState state) {
        return state.multiply(SpellStats.POWER, multiplier);
    }

    /** Warp is paid once per cast, however many times the spell's branches pass through the part. */
    static void onPost(SpellCastEvent.Post event) {
        if (!(event.caster() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        int total = 0;
        for (SpellNode node : event.spell().nodes()) {
            if (SpellParts.behavior(level, node) instanceof WarpSurgeModifier surge) {
                total += surge.warp;
            }
        }
        if (total > 0) {
            int due = whole(player, total * HeldPrice.share());
            if (due > 0) {
                WarpHelper.addWarp(player, due, WarpType.TEMPORARY);
            }
        }
    }

    /** The whole warp owed now. The small margin keeps shares such as five fifths from falling just short of one. */
    private static int whole(Player player, float warp) {
        float due = OWED.getOrDefault(player, 0.0F) + warp;
        int now = (int) (due + 1.0E-3F);
        OWED.put(player, Math.max(0, due - now));
        return now;
    }
}
