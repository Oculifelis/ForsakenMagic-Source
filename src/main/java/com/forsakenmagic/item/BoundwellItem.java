package com.forsakenmagic.item;

import com.forsakenmagic.compat.NeoVitaeCompat;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.content.research.KnowledgeGrant;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * FM ItemBoundwell, Bound Scribing Tools: a hundred uses that do not refill on their own. Once they are spent, use them to
 * pay {@code boundwell.lp} LP (what the network lacks comes out of your health, Neo Vitae's rule) and they fill again,
 * along with some observation knowledge: TC4 gave four to seven of each primal to the aspect pool.
 */
public class BoundwellItem extends Item {
    public BoundwellItem(Properties properties) {
        super(properties);
    }

    private static boolean spent(ItemStack stack) {
        return stack.getDamageValue() >= stack.getMaxDamage();
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return spent(stack) || super.isFoil(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!spent(stack)) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer sp) {
            if (!sp.getAbilities().instabuild) {
                NeoVitaeCompat.syphonAndDamage(sp, (int) FMTuning.get("boundwell.lp"));
                if (!sp.isAlive()) {
                    return InteractionResultHolder.success(stack);
                }
            }
            stack.setDamageValue(0);
            // KnowledgeGrant(type, a, b) awards between progression/a and progression/b: half to a whole observation.
            new KnowledgeGrant(KnowledgeType.OBSERVATION, 2, 1).award(sp);
        }
        return InteractionResultHolder.success(stack);
    }
}
