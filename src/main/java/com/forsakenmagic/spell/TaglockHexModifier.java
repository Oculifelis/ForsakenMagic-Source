package com.forsakenmagic.spell;

import com.forsakenmagic.compat.WitcheryCompat;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Taglock Hex (new, 0.17, Witchery): when the caster holds a bound Witchery taglock in the off hand, the creature or
 * player it is bound to joins the spell's targets from this point on, wherever it stands, as long as it is loaded in
 * the caster's world. Once per cast. The part's vis multiplier in its JSON keeps it dear.
 */
public final class TaglockHexModifier extends AbstractModifierBehavior {
    public static final MapCodec<TaglockHexModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, TaglockHexModifier::new));

    /** Casts that already pulled their bound target in, so a spell that loops back through the part adds it once. */
    private static final Set<UUID> DONE = Collections.newSetFromMap(new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, Boolean> eldest) {
            return size() > 256;
        }
    });

    private final Optional<Holder<SoundEvent>> sound;

    public TaglockHexModifier(Optional<Holder<SoundEvent>> sound) {
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.TAGLOCK_HEX.get();
    }

    @Override
    protected List<SpellTarget> transform(CastContext ctx, List<SpellTarget> incoming) {
        LivingEntity caster = ctx.caster();
        if (caster == null) {
            return incoming;
        }
        ItemStack taglock = caster.getOffhandItem();
        LivingEntity bound = WitcheryCompat.taglockTarget(ctx.level(), taglock);
        if (bound == null || bound == caster) {
            return incoming;
        }
        for (SpellTarget target : incoming) {
            if (target.entity().filter(bound::equals).isPresent()) {
                return incoming;
            }
        }
        synchronized (DONE) {
            if (!DONE.add(ctx.castId())) {
                return incoming;
            }
        }
        List<SpellTarget> out = new ArrayList<>(incoming);
        out.add(SpellTarget.entity(bound, caster.getLookAngle()));
        ctx.level().sendParticles(ParticleTypes.WITCH, bound.getX(), bound.getY(0.6), bound.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
        ctx.level().sendParticles(ParticleTypes.WITCH, caster.getX(), caster.getY(0.6), caster.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
        FMSpell.play(ctx, sound, bound.position(), 0.8F, 0.7F);
        return out;
    }
}
