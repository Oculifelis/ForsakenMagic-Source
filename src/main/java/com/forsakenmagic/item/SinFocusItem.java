package com.forsakenmagic.item;

import com.leclowndu93150.thaumaturge.content.spell.item.FocusItem;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Sin focus (new, 0.17): a Thaumaturge spell focus bound to one sin. Its limits are the data map thaumaturge:spell_focus,
 * what it favours and taxes is forsakenmagic:sin_focus (see com.forsakenmagic.spell.SinFoci).
 */
public class SinFocusItem extends FocusItem {
    private final String sin;

    public SinFocusItem(String sin, Properties properties) {
        super(properties);
        this.sin = sin;
    }

    public String sin() {
        return sin;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("tooltip.forsakenmagic.sin_focus." + sin).withStyle(ChatFormatting.DARK_RED));
        super.appendHoverText(stack, context, display, builder, flag);
    }
}
