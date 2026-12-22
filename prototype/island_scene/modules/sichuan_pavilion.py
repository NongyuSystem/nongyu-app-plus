"""
川西重檐四角亭模块（SichuanPavilion）—— 全岛制高点地标。

结构契约：
- 局部原点 (0, 0, 0) 严格位于青石矮台底面中心（enforce_bottom_origin=True）。
- 青石收分矮台 + 入口小石阶。
- 4 根赭褐立柱 + 一圈低矮木栏杆 / 美人靠。
- 上下两层错落的小青瓦攒尖顶（檐角微翘 + 厚度 + 层间深木脖颈 + 旧铜宝顶）。
- 下檐挂 2 盏暗朱红小灯笼，作为独立子节点 `lanterns` 暴露。
"""
from palette import MaterialColor, register_palette_variants
from rng import SeededRng
from scene_core import MeshBuilder, NodeGroup

from .chuanxi_house import _add_lantern


def _add_pyramidal_eave(
    mesh: MeshBuilder,
    rng: SeededRng,
    tile_colors: list[MaterialColor],
    ridge_color: MaterialColor,
    timber: MaterialColor,
    base_y: float,
    outer_r: float,
    top_r: float,
    height: float,
    thick: float = 0.075,
    corner_lift: float = 0.14,
) -> None:
    """带厚度、四面攒尖与四角飞檐微翘的青瓦亭顶层。"""
    # 4 个外檐角（微翘） + 4 个边中点（下垂成柔和弧线）
    out_corners = [
        (outer_r, base_y + corner_lift, outer_r),
        (outer_r, base_y + corner_lift, -outer_r),
        (-outer_r, base_y + corner_lift, -outer_r),
        (-outer_r, base_y + corner_lift, outer_r),
    ]
    out_mids = [
        (outer_r, base_y, 0.0),
        (0.0, base_y, -outer_r),
        (-outer_r, base_y, 0.0),
        (0.0, base_y, outer_r),
    ]
    top_corners = [
        (top_r, base_y + height, top_r),
        (top_r, base_y + height, -top_r),
        (-top_r, base_y + height, -top_r),
        (-top_r, base_y + height, top_r),
    ]

    for i in range(4):
        j = (i + 1) % 4
        c_a = out_corners[i]
        c_b = out_corners[j]
        mid = out_mids[i]
        t_a = top_corners[i]
        t_b = top_corners[j]

        # 顶面：每边两块微色差青瓦面
        col1 = tile_colors[rng.int_range(0, len(tile_colors) - 1)]
        col2 = tile_colors[rng.int_range(0, len(tile_colors) - 1)]
        mesh.tri(col1, c_a, t_a, mid)
        mesh.tri(col2, mid, t_a, t_b)
        mesh.tri(col1, mid, t_b, c_b)

        # 下檐厚度与封边
        c_ab = (c_a[0], c_a[1] - thick, c_a[2])
        c_bb = (c_b[0], c_b[1] - thick, c_b[2])
        mid_b = (mid[0], mid[1] - thick, mid[2])
        t_ab = (t_a[0], t_a[1] - thick, t_a[2])
        t_bb = (t_b[0], t_b[1] - thick, t_b[2])

        mesh.quad(ridge_color, c_ab, mid_b, mid, c_a)
        mesh.quad(ridge_color, mid_b, c_bb, c_b, mid)
        # 底面
        mesh.tri(timber, mid_b, t_ab, c_ab)
        mesh.tri(timber, t_bb, t_ab, mid_b)
        mesh.tri(timber, c_bb, t_bb, mid_b)


def create_sichuan_pavilion(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    """
    返回独立的川西重檐四角亭容器（局部原点严格位于青石矮台底面中心 Y = 0.0）。
    子节点 `lanterns` 独立暴露下檐灯笼。
    """
    stone_colors = register_palette_variants(palette, "chuanxi_stone", (-0.02, 0.0, 0.025))
    tile_colors = register_palette_variants(palette, "chuanxi_tile", (-0.025, 0.0, 0.025))
    ridge = palette["chuanxi_ridge"]
    timber = palette["chuanxi_timber"]
    pillar = palette["chuanxi_pillar"]
    finial = palette["chuanxi_finial"]
    lantern_red = palette["chuanxi_lantern"]

    group = NodeGroup(name="SichuanPavilion", enforce_bottom_origin=True)
    m = group.mesh

    # 1. 青石矮台（两层收分 + 前侧小石阶）
    m.box_grounded(stone_colors[0], 1.72, 0.16, 1.72, oy=0.0)
    m.box_grounded(stone_colors[2], 1.48, 0.14, 1.48, oy=0.16)
    base_y = 0.30
    m.box_grounded(stone_colors[1], 0.62, 0.11, 0.22, ox=0.0, oy=0.0, oz=0.92)

    # 2. 四根沉稳赭褐立柱
    col_off = 0.54
    col_h = 1.06
    for sx in (-1.0, 1.0):
        for sz in (-1.0, 1.0):
            # 柱础石
            m.cyl_grounded(stone_colors[0], 0.095, 0.08, 0.06, segs=6, ox=sx * col_off, oy=base_y, oz=sz * col_off)
            # 立柱
            m.cyl_grounded(pillar, 0.058, 0.054, col_h, segs=6, ox=sx * col_off, oy=base_y + 0.06, oz=sz * col_off)

    # 3. 低矮木栏杆 / 美人靠（留出 +Z 正面入口）
    rail_y = base_y + 0.28
    # 左、右、后三面座板与靠背横杠
    m.box_centered(timber, 0.10, 0.05, col_off * 2.0, cx=-col_off, cy=rail_y - 0.08, cz=0.0)
    m.box_centered(timber, 0.06, 0.05, col_off * 2.0, cx=-col_off, cy=rail_y + 0.10, cz=0.0)
    m.box_centered(timber, 0.10, 0.05, col_off * 2.0, cx=col_off, cy=rail_y - 0.08, cz=0.0)
    m.box_centered(timber, 0.06, 0.05, col_off * 2.0, cx=col_off, cy=rail_y + 0.10, cz=0.0)
    m.box_centered(timber, col_off * 2.0, 0.05, 0.10, cx=0.0, cy=rail_y - 0.08, cz=-col_off)
    m.box_centered(timber, col_off * 2.0, 0.05, 0.06, cx=0.0, cy=rail_y + 0.10, cz=-col_off)

    # 4. 檐枋横梁圈
    beam_y = base_y + col_h + 0.03
    for sz in (-1.0, 1.0):
        m.box_centered(timber, col_off * 2.15, 0.09, 0.09, cx=0.0, cy=beam_y, cz=sz * col_off)
    for sx in (-1.0, 1.0):
        m.box_centered(timber, 0.09, 0.09, col_off * 2.15, cx=sx * col_off, cy=beam_y, cz=0.0)

    # 5. 下层青瓦重檐（宽大微翘）
    lower_eave_y = beam_y + 0.04
    _add_pyramidal_eave(
        m, rng, tile_colors, ridge, timber,
        base_y=lower_eave_y, outer_r=1.08, top_r=0.44, height=0.46, thick=0.075, corner_lift=0.14,
    )

    # 层间深木脖颈
    neck_y = lower_eave_y + 0.42
    m.box_grounded(pillar, 0.66, 0.28, 0.66, oy=neck_y)
    m.box_centered(timber, 0.72, 0.06, 0.72, cx=0.0, cy=neck_y + 0.27, cz=0.0)

    # 6. 上层青瓦攒尖顶（飞檐微翘 + 顶心旧铜宝顶）
    upper_eave_y = neck_y + 0.26
    _add_pyramidal_eave(
        m, rng, tile_colors, ridge, timber,
        base_y=upper_eave_y, outer_r=0.78, top_r=0.06, height=0.58, thick=0.065, corner_lift=0.13,
    )
    # 宝顶
    finial_y = upper_eave_y + 0.56
    m.cyl_grounded(finial, 0.11, 0.07, 0.08, segs=6, oy=finial_y)
    m.cyl_grounded(finial, 0.08, 0.015, 0.22, segs=6, oy=finial_y + 0.08)

    # 7. 独立子节点 lanterns：下檐挂 2 盏暗朱红小灯笼
    lanterns = NodeGroup(name="lanterns")
    _add_lantern(lanterns, "PavilionLantern_L", x=-0.78, y=lower_eave_y + 0.02, z=0.78, timber=timber, lantern_red=lantern_red)
    _add_lantern(lanterns, "PavilionLantern_R", x=0.78, y=lower_eave_y + 0.02, z=0.78, timber=timber, lantern_red=lantern_red)
    group.add(lanterns)

    return group
