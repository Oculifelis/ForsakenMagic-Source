# Forsaken Magic for Minecraft 1.21.1

Same mod id (forsakenmagic) and version (0.13.0) as the 26.1.2 build at the repo root. NeoForge 21.1.259,
Thaumaturge 1.21.1 1.1.0, Curios 9.5.1, lithostitched 1.8.1. JEI 19.64 support kept. Fundamentum 2.4.2 is required, as at the root.

Compat kept: Neo Vitae (Eldritch Orb, ritual, Life Essence focus, blood rods), EvilCraft blood, Botania (Mana Drain, and the
Botania content below),
Malum (Spirit Reap), JEI, and every mob table, tag and recipe gated on a mod id. Those mods load on 1.21.1.

Only on 1.21.1, because Botania has no 26.1 build: livingwood and dreamwood cores, the dreamwood staff, manasteel,
elementium and terrasteel caps, and the Bloodthorn, Euclidaisy, Whisperweed and Tainthistle flowers (`compat/botania`, loaded
only with Botania; recipes and research gated on `botania`).

Off on 1.21.1 because the other mod has no 1.21.1 build (recipes and entries stay gated on the mod id, code is inert):
- Warp Transfer focus (Warp Theory port), Tithe focus (Thaumaturgic Concilium), Hexblight focus (Tainted Magic).

Left out of 1.21.1 entirely because Ars Magica Legacy has no 1.21.1 build: the witchwood core and staff, the vinteum
and sunstone caps, their research, recipes, aspects and mob entries (removed 2026-12-15).

Cosmetic: taint leaves are plain leaves; 1.21.1 has no falling-leaf particles.

What works differently underneath:
- Recipes use the 1.21.1 ingredient format and result components (`tools/to_1211.py`).
- Item models are plain `models/item` files; `client/FMClient` registers the morphic tool tint and the mob crystal
  `forsakenmagic:filled` property, reading the same data the 26.1.2 `items/` definitions read.
- 1.21.1 has no trade set registry. `FMVillagers` loads the same `trade_set` and `villager_trade` JSON itself and hands the
  trades to `VillagerTradesEvent`. The villager picks two trades per level, as in vanilla.
- The Wrath Cage drops its crystal from `onRemove`; save data uses `CompoundTag`.
- `LegacyIds` uses the 1.21.1 `PlayerKnowledge` class for the old forbidden id migration.
- `client/HiddenTestProbe` is a dev check that only arms when the hidden test kit's properties file is in the game folder.

Data under src/main/resources is a converted copy of the root's resources. After changing data at the root, run
`python tools/to_1211.py` from the repo root. It then lays `src/overlay/resources` over the copy: 1.21.1-only data
(the Botania parts) written by `tools/gen_botania.py` and textures from `tools/art_botania.py`. Overlay files that
already exist in the copy are merged (tag values, data map values, lang and tuning keys). `python tools/javac_1211.py` type-checks without Gradle (its classpath
takes the newest cached libraries, so Gradle still has the last word).

Thaumaturge and Neo Vitae jars: see `libs/README.md` (not committed).
