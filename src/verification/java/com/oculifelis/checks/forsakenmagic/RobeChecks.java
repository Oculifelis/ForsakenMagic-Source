package com.oculifelis.checks.forsakenmagic;

import com.fundamentum.compat.discount.AspectDiscounts;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/**
 * Vice robe sets: every piece exists, goes in its armour slot, carries its share of the 3% discount and shows the
 * discount line; only the robe shows its sin perk line, and every line has English text.
 */
@GameTestHolder(VerificationChecks.ID)
@PrefixGameTestTemplate(false)
public final class RobeChecks {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NS = VerificationChecks.ID;
    private static final String TARGET = "forsakenmagic";
    private static final String[] SINS = {"wrath", "envy", "gluttony", "greed", "lust", "pride", "sloth"};
    private static final String[] PIECES = {"hood", "robe", "leggings", "boots"};
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private RobeChecks() {
    }

    private static JsonObject lang() {
        try (InputStream stream = com.forsakenmagic.ForsakenMagic.class.getResourceAsStream("/assets/" + TARGET + "/lang/en_us.json")) {
            if (stream == null) throw new IllegalStateException("Missing English lang file");
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void keys(Component c, Set<String> out) {
        if (c.getContents() instanceof TranslatableContents t) {
            out.add(t.getKey());
        }
        for (Component sib : c.getSiblings()) keys(sib, out);
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "vice_robe_sets", timeoutTicks = 40)
    public static void viceRobeSets(GameTestHelper h) {
        JsonObject lang = lang();
        Map<String, Item> items = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
            if (TARGET.equals(key.getNamespace())) items.put(key.getPath(), item);
        }
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        int lines = 0;
        for (String sin : SINS) {
            double total = 0;
            for (int i = 0; i < PIECES.length; i++) {
                String path = PIECES[i] + "_" + sin;
                Item item = items.get(path);
                h.assertTrue(item != null, "Vice robe piece registered: " + path);
                ItemStack stack = item.getDefaultInstance();
                EquipmentSlot slot = player.getEquipmentSlotForItem(stack);
                h.assertTrue(slot == SLOTS[i], path + " equips to " + SLOTS[i] + ", not " + slot);
                AspectDiscounts.Discount d = stack.getItemHolder().getData(AspectDiscounts.ITEM_MAP);
                h.assertTrue(d != null && !d.aspects().isEmpty(), path + " has a vis discount");
                for (float v : d.aspects().values()) total += v;
                List<Component> tip = new ArrayList<>();
                NeoForge.EVENT_BUS.post(new ItemTooltipEvent(stack, player, tip, TooltipFlag.NORMAL, Item.TooltipContext.of(h.getLevel())));
                Set<String> keys = new HashSet<>();
                for (Component c : tip) keys(c, keys);
                h.assertTrue(keys.contains("tooltip.forsakenmagic.aspect_discount"), path + " tooltip shows its vis discount, got " + keys);
                String perk = "tooltip.forsakenmagic.robe_perk." + sin;
                boolean robe = PIECES[i].equals("robe");
                h.assertTrue(keys.contains(perk) == robe, path + (robe ? " tooltip shows " : " tooltip does not show ") + perk + ", got " + keys);
                for (String k : keys) {
                    if (k.startsWith("tooltip.forsakenmagic.")) h.assertTrue(lang.has(k) && !lang.get(k).getAsString().isBlank(), "English text for " + k);
                }
                lines += tip.size();
            }
            h.assertTrue(Math.abs(total - 3.0) < 1.0E-4, "the " + sin + " set saves 3% vis in total, got " + total);
        }
        LOG.info("CHECKS {} vice robe sets: {} sets, {} pieces, {} tooltip lines checked", TARGET, SINS.length, SINS.length * PIECES.length, lines);
        h.succeed();
    }
}
