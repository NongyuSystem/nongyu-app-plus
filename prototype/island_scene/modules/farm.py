"""
川西微缩农田模块（Farm）。

结构契约：
- 局部原点 (0, 0, 0) 严格位于田块底面中心（enforce_bottom_origin=True）。
- 低矮木条/竹木田埂边框 + 4 条微隆起耕土田垄。
- 支持两种作物形态：`crop_variant = 0`（翠绿白菜菜圃 + 暗朱红小果点缀），`crop_variant = 1`（金黄油菜/稻谷田）。
"""
import math

from palette import MaterialColor, register_palette_variants
from rng import SeededRng
from scene_core import MeshBuilder, NodeGroup


def _add_crop_tuft(
    mesh: MeshBuilder,
    rng: SeededRng,
    outer_col: MaterialColor,
    inner_col: MaterialColor,
    cx: float,
    cy: float,
    cz: float,
    r: float,
    h: float,
) -> None:
    """低模小菜丛 / 稻穗丛（两层错落多面体）。"""
    segs = 6
    phase = rng.range(0.0, math.tau)
    bot, mid = [], []
    for i in range(segs):
        a = (i / segs) * math.tau + phase
        jr = rng.range(0.84, 1.16)
        bot.append((cx + math.cos(a) * r * 0.72 * jr, cy, cz + math.sin(a) * r * 0.72 * jr))
        mid.append((cx + math.cos(a) * r * 1.02 * jr, cy + h * 0.56, cz + math.sin(a) * r * 1.02 * jr))
    for i in range(segs):
        j = (i + 1) % segs
        mesh.quad(outer_col, bot[i], mid[i], mid[j], bot[j])
        mesh.tri(inner_col, (cx, cy + h, cz), mid[j], mid[i])


def create_farm(
    rng: SeededRng,
    palette: dict[str, MaterialColor],
    crop_variant: int = 0,
) -> NodeGroup:
    """返回独立的川西微缩农田容器，局部原点位于底面中心 Y = 0.0。"""
    soils = register_palette_variants(palette, "soil_warm", (-0.035, 0.0, 0.035))
    wood = palette["wood_warm"]
    leaf_dark = palette["crop_leaf_dark"]
    leaf_fresh = palette["crop_leaf_fresh"]
    gold = palette["ginkgo_gold"]
    bright = palette["ginkgo_bright"]
    berry = palette["chuanxi_lantern"]

    group = NodeGroup(name="Farm", enforce_bottom_origin=True)
    m = group.mesh

    plot_w, plot_d = 2.04, 1.48
    # 1. 低矮深木田埂边框
    border_h = 0.14
    border_t = 0.09
    m.box_grounded(wood, plot_w + border_t * 2, border_h, border_t, oz=-plot_d * 0.5 - border_t * 0.5)
    m.box_grounded(wood, plot_w + border_t * 2, border_h, border_t, oz=plot_d * 0.5 + border_t * 0.5)
    m.box_grounded(wood, border_t, border_h, plot_d, ox=-plot_w * 0.5 - border_t * 0.5)
    m.box_grounded(wood, border_t, border_h, plot_d, ox=plot_w * 0.5 + border_t * 0.5)

    # 2. 耕土底板 + 4 条微隆起田垄
    m.box_grounded(soils[0], plot_w, 0.09, plot_d, oy=0.0)
    ridge_count = 4
    ridge_w = 0.34
    for r_idx in range(ridge_count):
        rz = -plot_d * 0.36 + (r_idx / (ridge_count - 1)) * (plot_d * 0.72)
        soil_col = soils[1 + (r_idx % 2)]
        m.box_grounded(soil_col, plot_w - 0.12, 0.10, ridge_w, oy=0.07, oz=rz)

        # 3. 每条田垄种植 4 簇低模作物
        for c_idx in range(4):
            cx = -plot_w * 0.36 + (c_idx / 3) * (plot_w * 0.72) + rng.range(-0.04, 0.04)
            cz = rz + rng.range(-0.03, 0.03)
            if crop_variant % 2 == 0:
                _add_crop_tuft(
                    m, rng, leaf_dark, leaf_fresh,
                    cx=cx, cy=0.16, cz=cz,
                    r=rng.range(0.11, 0.145), h=rng.range(0.16, 0.22),
                )
                # 偶发一点暗朱红小果/小萝卜点缀
                if (r_idx + c_idx) % 3 == 0:
                    m.box_grounded(berry, 0.07, 0.06, 0.07, ox=cx + 0.08, oy=0.17, oz=cz + 0.05)
            else:
                _add_crop_tuft(
                    m, rng, leaf_dark, gold if (c_idx + r_idx) % 2 == 0 else bright,
                    cx=cx, cy=0.16, cz=cz,
                    r=rng.range(0.115, 0.15), h=rng.range(0.20, 0.28),
                )

    return group
