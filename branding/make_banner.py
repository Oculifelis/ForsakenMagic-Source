"""Forsaken Magic's CurseForge banner and icon in the Thaumaturge addons' family look (_toolkit/logokit/thaumfamily.py).
Run from anywhere: python branding/make_banner.py  -> branding/banner_*.png, branding/icon_*.png"""
import sys
sys.path.insert(0, "H:/AI_MC_Modding/_toolkit/logokit")
from thaumfamily import run

run(__file__, "Forsaken Magic", ramp="item/blood_rapier.png", emblem="item/envy_shard.png", seed=9)

# The picked icon (review round icon-eight-r1) is kept as a 20x20 source; it replaces the old script-drawn one.
import os
from PIL import Image
_d = os.path.dirname(os.path.abspath(__file__))
_src = Image.open(os.path.join(_d, "icon_source_20x20.png")).convert("RGBA")
_src.save(os.path.join(_d, "icon_1x.png"))
for _n in (400, 1000, 2000):
    _src.resize((_n, _n), Image.NEAREST).save(os.path.join(_d, f"icon_{_n}x{_n}.png"))
