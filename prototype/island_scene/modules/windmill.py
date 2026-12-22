"""
川西木构风车模块（Windmill）。

结构契约：
- 局部原点 (0, 0, 0) 严格位于青石台基底面中心（enforce_bottom_origin=True）。
- 青石八棱台基 + 暖米白收分塔身 + 外露深胡桃木立柱与腰枋（与川西民居视觉统一）。
- 顶部小青瓦攒尖帽 + 旧铜宝顶。
- 帆叶封装为独立子节点 `windmill_blades`（原点严格位于旋转轴心 `(0, hub_y, hub_z)`），
  供 Filament 运行时绕局部 Z 轴实时慢速旋转！
"""
import math

from palette import MaterialColor, register_palette_variants
from rng import SeededRng
from scene_core import NodeGroup


def create_windmill(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    """返回独立的川西木构风车容器，含独立旋转子节点 `windmill_blades`。"""
    _ = rng
    stone_colors = register_palette_variants(palette, "chuanxi_stone", (-0.025, 0.0, 0.025))
    wall = palette["chuanxi_wall"]
    timber = palette["chuanxi_timber"]
    pillar = palette["chuanxi_pillar"]
    tile = palette["chuanxi_tile"]
    ridge = palette["chuanxi_ridge"]
    paper = palette["chuanxi_paper"]
    finial = palette["chuanxi_finial"]
    sail = palette["windmill_sail"]

    group = NodeGroup(name="Windmill", enforce_bottom_origin=True)
    m = group.mesh

    # 1. 青石八棱台基
    m.cyl_grounded(stone_colors[0], r_bot=0.96, r_top=0.84, height=0.22, segs=8, oy=0.0)
    m.cyl_grounded(stone_colors[2], r_bot=0.80, r_top=0.74, height=0.14, segs=8, oy=0.22)
    base_y = 0.36

    # 2. 暖米白收分塔身（下层粉墙 + 上层木阁楼）
    lower_h = 1.48
    m.cyl_grounded(wall, r_bot=0.66, r_top=0.50, height=lower_h, segs=8, oy=base_y)

    # 外露深胡桃木立柱（4 根纵向通柱）+ 2 道腰枋圈
    for i in range(4):
        a = (i / 4) * math.tau + math.pi * 0.25
        ca, sa = math.cos(a), math.sin(a)
        m.box_grounded(timber, 0.08, lower_h + 0.06, 0.08, ox=ca * 0.54, oy=base_y, oz=sa * 0.54)
    m.cyl_grounded(timber, r_bot=0.61, r_top=0.60, height=0.08, segs=8, oy=base_y + 0.72)
    m.cyl_grounded(timber, r_bot=0.55, r_top=0.54, height=0.10, segs=8, oy=base_y + lower_h - 0.04)

    # 正面（+Z）深色小木门与上层小宣纸窗
    m.box_grounded(timber, 0.36, 0.62, 0.08, ox=0.0, oy=base_y, oz=0.58)
    m.box_grounded(pillar, 0.28, 0.56, 0.06, ox=0.0, oy=base_y + 0.02, oz=0.60)
    m.box_centered(finial, 0.03, 0.03, 0.03, cx=0.07, cy=base_y + 0.30, cz=0.635)

    m.box_centered(timber, 0.32, 0.30, 0.06, cx=0.0, cy=base_y + 1.12, cz=0.50)
    m.box_centered(paper, 0.24, 0.22, 0.05, cx=0.0, cy=base_y + 1.12, cz=0.51)
    m.box_centered(timber, 0.26, 0.025, 0.055, cx=0.0, cy=base_y + 1.12, cz=0.52)
    m.box_centered(timber, 0.025, 0.24, 0.055, cx=0.0, cy=base_y + 1.12, cz=0.52)

    # 3. 上段深木阁楼 + 小青瓦八角攒尖帽 + 旧铜宝顶
    loft_y = base_y + lower_h + 0.04
    loft_h = 0.68
    m.cyl_grounded(pillar, r_bot=0.56, r_top=0.50, height=loft_h, segs=8, oy=loft_y)
    m.cyl_grounded(timber, r_bot=0.60, r_top=0.60, height=0.07, segs=8, oy=loft_y + loft_h - 0.02)

    roof_y = loft_y + loft_h + 0.02
    m.cyl_grounded(tile, r_bot=0.82, r_top=0.09, height=0.72, segs=8, oy=roof_y)
    m.cyl_grounded(ridge, r_bot=0.85, r_top=0.81, height=0.06, segs=8, oy=roof_y - 0.03)
    m.cyl_grounded(finial, r_bot=0.09, r_top=0.015, height=0.22, segs=6, oy=roof_y + 0.70)

    # 4. 水平伸出木轴（连接塔身与风车帆叶）
    hub_y = loft_y + loft_h * 0.46
    hub_z = 0.74
    m.box_centered(timber, 0.14, 0.14, 0.44, cx=0.0, cy=hub_y, cz=0.52)

    # 5. 独立旋转节点 windmill_blades（原点严格位于轴心 (0, hub_y, hub_z)）
    blades = NodeGroup(name="windmill_blades", translation=(0.0, hub_y, hub_z))
    bm = blades.mesh
    # 中央旧铜轴心帽
    bm.box_centered(timber, 0.18, 0.18, 0.12, cx=0.0, cy=0.0, cz=0.0)
    bm.box_centered(finial, 0.11, 0.11, 0.16, cx=0.0, cy=0.0, cz=0.02)

    arm_len = 1.48
    for i in range(4):
        ang = (i / 4) * math.tau + 0.35
        ca, sa = math.cos(ang), math.sin(ang)
        # 垂直臂方向
        px, py = -sa, ca

        def pt(r: float, side: float, z: float) -> tuple[float, float, float]:
            return (ca * r + px * side, sa * r + py * side, z)

        # 主木臂（略微细长）
        bm.quad(timber, pt(0.08, -0.04, 0.02), pt(arm_len, -0.028, 0.02), pt(arm_len, 0.028, 0.02), pt(0.08, 0.04, 0.02))
        bm.quad(timber, pt(0.08, 0.04, -0.03), pt(arm_len, 0.028, -0.03), pt(arm_len, -0.028, -0.03), pt(0.08, -0.04, -0.03))

        # 迎风米白帆布叶片（双面 + 微斜迎风角，带 3 根横向细木撑）
        sail_r0, sail_r1 = 0.34, arm_len - 0.04
        sail_w = 0.34
        z_in, z_out = 0.045, -0.035
        s0 = pt(sail_r0, 0.03, z_in)
        s1 = pt(sail_r1, 0.03, z_in)
        s2 = pt(sail_r1, sail_w, z_out)
        s3 = pt(sail_r0, sail_w, z_out)
        bm.quad(sail, s0, s1, s2, s3)
        bm.quad(sail, s3, s2, s1, s0)

        # 横向细木撑格栅
        for frac in (0.0, 0.34, 0.68, 1.0):
            rr = sail_r0 + (sail_r1 - sail_r0) * frac
            bm.quad(
                timber,
                pt(rr - 0.015, 0.02, z_in + 0.012),
                pt(rr + 0.015, 0.02, z_in + 0.012),
                pt(rr + 0.015, sail_w + 0.01, z_out + 0.012),
                pt(rr - 0.015, sail_w + 0.01, z_out + 0.012),
            )

    group.add(blades)
    return group
