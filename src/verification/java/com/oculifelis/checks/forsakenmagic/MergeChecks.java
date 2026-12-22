package com.oculifelis.checks.forsakenmagic;

import com.leclowndu93150.thaumaturge.content.wands.ItemWandCap;
import com.leclowndu93150.thaumaturge.content.wands.ItemWandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** Checks for the 0.21.0 work of 2026-12-22: saved data from older builds, retired shards, the Corpus aspect and drops. */
@GameTestHolder(VerificationChecks.ID)
@PrefixGameTestTemplate(false)
public final class MergeChecks {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NS = VerificationChecks.ID;
    private static final String FLOOR = "totem_floor";

    private MergeChecks() {
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    /** A stack read from the text it was saved as. */
    private static ItemStack saved(GameTestHelper h, String snbt) {
        try {
            CompoundTag tag = TagParser.parseTag(snbt);
            return ItemStack.parse(h.getLevel().registryAccess(), tag).orElse(ItemStack.EMPTY);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(snbt, e);
        }
    }

    /** Wands and loose parts saved by 0.19.0 and older with the Ars Magica parts this version no longer has. */
    @GameTest(templateNamespace = NS, template = FLOOR, batch = "merge_saves", timeoutTicks = 100)
    public static void oldWandParts(GameTestHelper h) {
        String[][] wands = {
                // saved cap, saved rod, cap now, rod now
                {"thaumaturge:gold", "forsakenmagic:witchwood", "thaumaturge:gold", "forsakenmagic:infernal"},
                {"forsakenmagic:vinteum", "forsakenmagic:witchwood_staff", "thaumaturge:thaumium", "thaumaturge:silverwood_staff"},
                {"forsakenmagic:sunstone", "forbidden:witchwood", "thaumaturge:gold", "forsakenmagic:infernal"},
                {"forbidden:vinteum", "thaumaturge:silverwood", "thaumaturge:thaumium", "thaumaturge:silverwood"}};
        for (String[] w : wands) {
            ItemStack wand = saved(h, "{id:\"thaumaturge:wand\",count:1,components:{\"thaumaturge:wand_parts\":{cap:\"" + w[0] + "\",rod:\"" + w[1] + "\"}}}");
            WandParts parts = wand.get(TTDataComponents.WAND_PARTS.get());
            h.assertTrue(parts != null, "wand saved with " + w[0] + " and " + w[1] + " keeps its parts, got " + wand.getComponentsPatch());
            String cap = String.valueOf(TTWandParts.caps().getKey(parts.cap()));
            String rod = String.valueOf(TTWandParts.rods().getKey(parts.rod()));
            h.assertTrue(cap.equals(w[2]) && rod.equals(w[3]), "wand saved with " + w[0] + " and " + w[1] + " reads " + cap + " and " + rod);
        }
        for (String rod : new String[]{"wand_rod_witchwood", "staff_rod_witchwood"}) {
            h.assertTrue(saved(h, "{id:\"forsakenmagic:" + rod + "\",count:1}").getItem() instanceof ItemWandRod, rod + " still reads as a core");
        }
        for (String cap : new String[]{"wand_cap_vinteum", "wand_cap_sunstone"}) {
            h.assertTrue(saved(h, "{id:\"forsakenmagic:" + cap + "\",count:1}").getItem() instanceof ItemWandCap, cap + " still reads as a cap");
        }
        LOG.info("[MergeChecks] old wand parts: {} wands and 4 loose parts keep a core and caps", wands.length);
        h.succeed();
    }
}
