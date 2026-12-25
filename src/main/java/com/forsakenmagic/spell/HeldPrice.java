package com.forsakenmagic.spell;

import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellStat;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;

/**
 * The part of a spell's listed price that the running cast owes. A held (channeled) spell casts again every few ticks and
 * each pulse pays Thaumaturge vis for its own length only, so a pulse owes the same part of every other price: one listed
 * price for each second held. All other casts owe the whole price. Server thread only.
 */
public final class HeldPrice {
    /** Carried by the spell's state for parts that charge while they run, which can be after the cast has returned. */
    public static final SpellStat SHARE = new SpellStat(ForsakenMagic.id("pulse_share"), 1.0F);

    private static float current = 1;
    private static float inner = 1;

    private HeldPrice() {
    }

    /** A wand cast starts. {@code visShare} is the part of the vis price it pays. */
    public static float begin(Spell spell, float visShare) {
        current = spell.style() == CastStyle.CHANNELED ? visShare : 1;
        return current;
    }

    /** A cast without a wand starts, perhaps from inside another. Returns the share to give back to {@link #end}. */
    public static float beginInner() {
        float before = current;
        current = inner;
        return before;
    }

    public static void end(float before) {
        current = before;
    }

    public static float share() {
        return current;
    }

    public static SpellState mark(SpellState state) {
        return current == 1 ? state : state.with(SHARE, current);
    }

    /** Runs a cast that repeats a pulse, which owes no more than that pulse did. */
    static void repeat(float share, Runnable cast) {
        float before = inner;
        inner = share;
        try {
            cast.run();
        } finally {
            inner = before;
        }
    }
}
