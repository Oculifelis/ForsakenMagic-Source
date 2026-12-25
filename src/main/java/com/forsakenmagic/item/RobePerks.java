package com.forsakenmagic.item;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Vice robe sin perks (new, 0.19, round forsaken-robes-r1 pick B). Only the robe (chest piece) of each sin has one; the
 * hood, leggings and boots carry only their share of the vis discount. Every number is tuning {@code vice_robe.*}:
 * <ul>
 * <li>Wrath: Strength while health is below a share of max health.</li>
 * <li>Envy: a living attacker that hurts the wearer gets Weakness.</li>
 * <li>Pride: armour toughness (transient attribute modifier).</li>
 * <li>Lust: Regeneration after the wearer kills something.</li>
 * <li>Sloth: hunger exhaustion gained while standing still is taken back (a share of it is kept).</li>
 * <li>Greed: Luck (transient attribute modifier) and a share more experience from every gain.</li>
 * <li>Gluttony: each food eaten restores more hunger.</li>
 * </ul>
 */
public final class RobePerks {
    public static final List<String> SINS = List.of("wrath", "envy", "gluttony", "greed", "lust", "pride", "sloth");
    private static final Identifier PRIDE_ID = ForsakenMagic.id("vice_robe_pride");
    private static final Identifier GREED_ID = ForsakenMagic.id("vice_robe_greed");
    /** Sloth: where the player stood and how much exhaustion they had at the start of the last tick. */
    private static final Map<Player, double[]> STILL = new WeakHashMap<>();

    private RobePerks() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RobePerks::onTickPre);
        NeoForge.EVENT_BUS.addListener(RobePerks::onTickPost);
        NeoForge.EVENT_BUS.addListener(RobePerks::onHurt);
        NeoForge.EVENT_BUS.addListener(RobePerks::onDeath);
        NeoForge.EVENT_BUS.addListener(RobePerks::onXp);
        NeoForge.EVENT_BUS.addListener(RobePerks::onEat);
    }

    /** The sin of a vice robe (chest piece) stack, or null. */
    public static String robeSin(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!ForsakenMagic.MODID.equals(key.getNamespace()) || !key.getPath().startsWith("robe_")) {
            return null;
        }
        String sin = key.getPath().substring(5);
        return SINS.contains(sin) ? sin : null;
    }

    /** True if {@code entity} wears the robe of {@code sin} in its chest slot. */
    public static boolean wears(LivingEntity entity, String sin) {
        return sin.equals(robeSin(entity.getItemBySlot(EquipmentSlot.CHEST)));
    }

    private static double t(String key) {
        return FMTuning.get("vice_robe." + key);
    }

    private static int level(String key) {
        return Math.max(1, (int) Math.round(t(key)));
    }

    private static int ticks(String key) {
        return Math.max(1, (int) Math.round(t(key) * 20));
    }

    /** 26.1 FoodData has no exhaustion getter or setter; the game ships unobfuscated, so the field is read by name. */
    private static final java.lang.reflect.Field EXHAUSTION = exhaustionField();

    private static java.lang.reflect.Field exhaustionField() {
        try {
            java.lang.reflect.Field f = net.minecraft.world.food.FoodData.class.getDeclaredField("exhaustionLevel");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static float exhaustion(net.minecraft.world.food.FoodData food) {
        try {
            return EXHAUSTION.getFloat(food);
        } catch (IllegalAccessException e) {
            return 0F;
        }
    }

    private static void setExhaustion(net.minecraft.world.food.FoodData food, float value) {
        try {
            EXHAUSTION.setFloat(food, value);
        } catch (IllegalAccessException ignored) {
        }
    }

    private static void onTickPre(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        if (!wears(player, "sloth")) {
            STILL.remove(player);
            return;
        }
        Vec3 pos = player.position();
        if (EXHAUSTION == null) {
            return;
        }
        float exhaustion = exhaustion(player.getFoodData());
        double[] last = STILL.get(player);
        if (last != null && pos.distanceToSqr(last[0], last[1], last[2]) < 1.0E-6 && exhaustion > last[3]) {
            // Exhaustion gained since the last tick while standing still is taken back before FoodData.tick spends it.
            exhaustion = (float) (last[3] + (exhaustion - last[3]) * t("sloth_drain_kept"));
            setExhaustion(player.getFoodData(), exhaustion);
        }
        STILL.put(player, new double[] {pos.x, pos.y, pos.z, exhaustion});
    }

    private static void onTickPost(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 10 != 0) {
            return;
        }
        String sin = robeSin(player.getItemBySlot(EquipmentSlot.CHEST));
        modifier(player, Attributes.ARMOR_TOUGHNESS, PRIDE_ID, "pride".equals(sin) ? t("pride_toughness") : 0);
        modifier(player, Attributes.LUCK, GREED_ID, "greed".equals(sin) ? t("greed_luck") : 0);
        if ("wrath".equals(sin) && player.getHealth() < player.getMaxHealth() * t("wrath_health_fraction")) {
            effect(player, MobEffects.STRENGTH, 30, level("wrath_strength_level"));
        }
    }

    private static void modifier(Player player, Holder<Attribute> attribute, Identifier id, double amount) {
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) {
            return;
        }
        if (amount == 0) {
            if (inst.hasModifier(id)) {
                inst.removeModifier(id);
            }
            return;
        }
        AttributeModifier current = inst.getModifier(id);
        if (current == null || current.amount() != amount) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static void effect(LivingEntity target, Holder<MobEffect> effect, int ticks, int level) {
        target.addEffect(new MobEffectInstance(effect, ticks, level - 1, true, true, true));
    }

    /** Envy: whoever hurts the wearer is weakened. */
    private static void onHurt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getHealthDamage() <= 0 || !(victim instanceof Player) || !wears(victim, "envy")) {
            return;
        }
        if (event.getSource().getEntity() instanceof LivingEntity attacker && attacker != victim && attacker.isAlive()) {
            effect(attacker, MobEffects.WEAKNESS, ticks("envy_weakness_seconds"), level("envy_weakness_level"));
        }
    }

    /** Lust: a kill brings Regeneration. */
    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getSource().getEntity() instanceof Player killer && killer != event.getEntity() && wears(killer, "lust")) {
            effect(killer, MobEffects.REGENERATION, ticks("lust_regen_seconds"), level("lust_regen_level"));
        }
    }

    /** Greed: a share more of every experience gain, the fraction rounded up or down at random by its size. */
    private static void onXp(PlayerXpEvent.XpChange event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || event.getAmount() <= 0 || !wears(player, "greed")) {
            return;
        }
        double bonus = event.getAmount() * t("greed_xp_bonus");
        long whole = (long) Math.floor(bonus);
        if (player.getRandom().nextDouble() < bonus - whole) {
            whole++;
        }
        event.setAmount((int) Math.min(Integer.MAX_VALUE, event.getAmount() + whole));
    }

    /** Gluttony: food restores more hunger (no extra saturation). */
    private static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()
                && event.getItem().has(DataComponents.FOOD) && wears(player, "gluttony")) {
            int extra = (int) Math.round(t("gluttony_hunger"));
            if (extra > 0) {
                player.getFoodData().eat(extra, 0.0F);
            }
        }
    }

    /** Describes the perk using text independent of server-side datapack tuning. */
    public static void tooltip(ItemStack stack, List<Component> lines) {
        String sin = robeSin(stack);
        if (sin != null) {
            lines.add(Component.translatable("tooltip.forsakenmagic.robe_perk." + sin).withStyle(ChatFormatting.GRAY));
        }
    }
}
