"""
川西穿斗式民居模块（ChuanxiHouse）。

结构契约：
- 局部原点 (0, 0, 0) 严格位于青石台基底面中心（enforce_bottom_origin=True）。
- 青石台基 + 2 级入口石阶。
- 暖米白墙体 + 略微凸出的深栗/炭褐色「井字 / 田字」穿斗式木构架。
- 低饱和深青灰小青瓦深出檐双坡屋顶（带厚度、正脊、四角微翘）。
- 正面内凹双开深色木门 + 「田字」木格窗。
- 屋檐下挂 2 盏极简多面体暗朱红小灯笼，作为独立子节点 `lanterns` 暴露。
"""
from palette import MaterialColor, register_palette_variants
from rng import SeededRng
from scene_core import MeshBuilder, NodeGroup


def _add_lantern(
    parent: NodeGroup,
    name: str,
    x: float,
    y: float,
    z: float,
    timber: MaterialColor,
    lantern_red: MaterialColor,
) -> NodeGroup:
    """单盏极简多面体暗朱红小灯笼（挂绳锚点在节点局部 y = 0 便于后续摇曳动画）。"""
    node = NodeGroup(name=name, translation=(x, y, z))
    # 挂绳
    node.mesh.box_grounded(timber, 0.025, 0.14, 0.025, oy=-0.14)
    # 顶部小盖
    node.mesh.cyl_grounded(timber, 0.06, 0.05, 0.03, segs=6, oy=-0.17)
    # 灯身（六棱鼓形两段）
    node.mesh.cyl_grounded(lantern_red, 0.095, 0.065, 0.08, segs=6, oy=-0.25)
    node.mesh.cyl_grounded(lantern_red, 0.065, 0.095, 0.08, segs=6, oy=-0.33)
    # 底部小盖与流苏
    node.mesh.cyl_grounded(timber, 0.045, 0.06, 0.025, segs=6, oy=-0.355)
    node.mesh.cyl_grounded(lantern_red, 0.012, 0.022, 0.09, segs=5, oy=-0.445)
    parent.add(node)
    return node


def _add_window_tianzi(
    mesh: MeshBuilder,
    timber: MaterialColor,
    paper: MaterialColor,
    cx: float,
    cy: float,
    cz: float,
    w: float,
    h: float,
    axis: str,
    sign: float,
) -> None:
    """在墙面嵌一扇带外露「田字」木格的宣纸窗框。"""
    t = 0.035  # 木框厚度
    d = 0.045  # 凸出墙面深度
    if axis == "z":
        pz = cz + sign * 0.015
        # 内衬暖米宣纸
        mesh.box_centered(paper, w - 0.04, h - 0.04, 0.02, cx=cx, cy=cy, cz=pz)
        # 外框四边
        mesh.box_centered(timber, w + t, t, d, cx=cx, cy=cy + h * 0.5, cz=pz + sign * 0.012)
        mesh.box_centered(timber, w + t, t, d, cx=cx, cy=cy - h * 0.5, cz=pz + sign * 0.012)
        mesh.box_centered(timber, t, h, d, cx=cx - w * 0.5, cy=cy, cz=pz + sign * 0.012)
        mesh.box_centered(timber, t, h, d, cx=cx + w * 0.5, cy=cy, cz=pz + sign * 0.012)
        # 中间十字「田字」格
        mesh.box_centered(timber, w, t * 0.72, d * 0.85, cx=cx, cy=cy, cz=pz + sign * 0.015)
        mesh.box_centered(timber, t * 0.72, h, d * 0.85, cx=cx, cy=cy, cz=pz + sign * 0.015)
    else:
        px = cx + sign * 0.015
        mesh.box_centered(paper, 0.02, h - 0.04, w - 0.04, cx=px, cy=cy, cz=cz)
        mesh.box_centered(timber, d, t, w + t, cx=px + sign * 0.012, cy=cy + h * 0.5, cz=cz)
        mesh.box_centered(timber, d, t, w + t, cx=px + sign * 0.012, cy=cy - h * 0.5, cz=cz)
        mesh.box_centered(timber, d, h, t, cx=px + sign * 0.012, cy=cy, cz=cz - w * 0.5)
        mesh.box_centered(timber, d, h, t, cx=px + sign * 0.012, cy=cy, cz=cz + w * 0.5)
        mesh.box_centered(timber, d * 0.85, t * 0.72, w, cx=px + sign * 0.015, cy=cy, cz=cz)
        mesh.box_centered(timber, d * 0.85, h, t * 0.72, cx=px + sign * 0.015, cy=cy, cz=cz)


def _add_gabled_roof(
    mesh: MeshBuilder,
    rng: SeededRng,
    tile_colors: list[MaterialColor],
    ridge_color: MaterialColor,
    timber: MaterialColor,
    half_x: float,
    half_z: float,
    eave_y: float,
    ridge_y: float,
    thick: float = 0.095,
    corner_lift: float = 0.14,
) -> None:
    """
    带厚度、深出檐、正脊与四角微翘的川西小青瓦双坡屋顶。
    屋脊沿 X 轴延伸，前后（+Z / -Z）双坡舒展。
    """
    # 前坡（+Z）与后坡（-Z），两端檐角做轻微上翘
    def roof_pt(sx: float, sz: float, y: float) -> tuple[float, float, float]:
        return (sx * half_x, y, sz * half_z)

    for sz in (1.0, -1.0):
        # 顶面：分为左右两半以便两端角轻微上翘
        r_l = (-half_x, ridge_y + 0.05, 0.0)
        r_m = (0.0, ridge_y, 0.0)
        r_r = (half_x, ridge_y + 0.05, 0.0)

        e_l = roof_pt(-1.0, sz, eave_y + corner_lift)
        e_m = roof_pt(0.0, sz, eave_y)
        e_r = roof_pt(1.0, sz, eave_y + corner_lift)

        # 下表面（厚度）
        r_lb = (r_l[0], r_l[1] - thick, r_l[2])
        r_mb = (r_m[0], r_m[1] - thick, r_m[2])
        r_rb = (r_r[0], r_r[1] - thick, r_r[2])

        e_lb = (e_l[0], e_l[1] - thick, e_l[2])
        e_mb = (e_m[0], e_m[1] - thick, e_m[2])
        e_rb = (e_r[0], e_r[1] - thick, e_r[2])

        c1 = tile_colors[rng.int_range(0, len(tile_colors) - 1)]
        c2 = tile_colors[rng.int_range(0, len(tile_colors) - 1)]
        c3 = tile_colors[rng.int_range(0, len(tile_colors) - 1)]
        c4 = tile_colors[rng.int_range(0, len(tile_colors) - 1)]

        if sz > 0:
            # +Z 坡顶面（法线朝前上）
            mesh.tri(c1, e_l, e_m, r_m)
            mesh.tri(c2, e_l, r_m, r_l)
            mesh.tri(c3, e_m, e_r, r_r)
            mesh.tri(c4, e_m, r_r, r_m)
            # 底面（法线朝后下）
            mesh.tri(timber, e_mb, e_lb, r_mb)
            mesh.tri(timber, e_lb, r_lb, r_mb)
            mesh.tri(timber, e_rb, e_mb, r_rb)
            mesh.tri(timber, e_mb, r_mb, r_rb)
            # 前檐封边
            mesh.quad(ridge_color, e_lb, e_mb, e_m, e_l)
            mesh.quad(ridge_color, e_mb, e_rb, e_r, e_m)
            # 左右山墙封边
            mesh.quad(ridge_color, r_lb, e_lb, e_l, r_l)
            mesh.quad(ridge_color, e_rb, r_rb, r_r, e_r)
        else:
            # -Z 坡顶面（法线朝后上）
            mesh.tri(c1, e_m, e_l, r_m)
            mesh.tri(c2, r_m, e_l, r_l)
            mesh.tri(c3, e_r, e_m, r_r)
            mesh.tri(c4, r_r, e_m, r_m)
            # 底面
            mesh.tri(timber, e_lb, e_mb, r_mb)
            mesh.tri(timber, r_lb, e_lb, r_mb)
            mesh.tri(timber, e_mb, e_rb, r_rb)
            mesh.tri(timber, r_mb, e_mb, r_rb)
            # 后檐封边
            mesh.quad(ridge_color, e_mb, e_lb, e_l, e_m)
            mesh.quad(ridge_color, e_rb, e_mb, e_m, e_r)
            # 左右山墙封边
            mesh.quad(ridge_color, e_lb, r_lb, r_l, e_l)
            mesh.quad(ridge_color, r_rb, e_rb, e_r, r_r)

    # 正脊（微微凸起，两端略微上翘装饰）
    mesh.box_grounded(ridge_color, half_x * 2.04, 0.085, 0.12, oy=ridge_y - 0.01)
    mesh.box_grounded(ridge_color, 0.14, 0.14, 0.14, ox=-half_x - 0.02, oy=ridge_y + 0.02)
    mesh.box_grounded(ridge_color, 0.14, 0.14, 0.14, ox=half_x + 0.02, oy=ridge_y + 0.02)


def create_chuanxi_house(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    """
    返回独立的川西穿斗式民居容器（局部原点严格位于台基底面中心 Y = 0.0）。
    子节点 `lanterns` 独立暴露两盏檐下灯笼，方便后续加微弱摇曳动画或点光源。
    """
    wall = palette["chuanxi_wall"]
    tile_colors = register_palette_variants(palette, "chuanxi_tile", (-0.025, 0.0, 0.025))
    ridge = palette["chuanxi_ridge"]
    timber = palette["chuanxi_timber"]
    stone_colors = register_palette_variants(palette, "chuanxi_stone", (-0.02, 0.0, 0.025))
    paper = palette["chuanxi_paper"]
    lantern_red = palette["chuanxi_lantern"]

    group = NodeGroup(name="ChuanxiHouse", enforce_bottom_origin=True)
    m = group.mesh

    # 1. 青石台基（略宽于墙体 + 2 级入口石阶）
    base_w, base_d, base_h = 2.48, 1.88, 0.24
    m.box_grounded(stone_colors[1], base_w, base_h, base_d, oy=0.0)
    # 入口 2 级小石阶（+Z 正面偏左，与大门对齐）
    door_x = -0.36
    m.box_grounded(stone_colors[2], 0.86, 0.12, 0.28, ox=door_x, oy=0.0, oz=base_d * 0.5 + 0.12)
    m.box_grounded(stone_colors[0], 0.94, 0.08, 0.22, ox=door_x, oy=0.0, oz=base_d * 0.5 + 0.34)

    # 2. 暖米白主体墙体
    wall_w, wall_d, wall_h = 2.16, 1.56, 1.24
    m.box_grounded(wall, wall_w, wall_h, wall_d, oy=base_h)

    # 左右山墙三角山尖（支撑双坡屋顶）
    ridge_y = base_h + wall_h + 0.62
    for sx in (-1.0, 1.0):
        px = sx * (wall_w * 0.5)
        f = (px, base_h + wall_h, wall_d * 0.5)
        b = (px, base_h + wall_h, -wall_d * 0.5)
        top = (px, ridge_y - 0.04, 0.0)
        if sx > 0:
            m.tri(wall, f, b, top)
        else:
            m.tri(wall, b, f, top)

    # 3. 穿斗式外露木构架（「井字 / 田字」柱梁，略微凸出墙面）
    beam_t = 0.068
    beam_d = 0.062
    # 四角立柱
    for sx in (-1.0, 1.0):
        for sz in (-1.0, 1.0):
            m.box_grounded(
                timber, beam_t * 1.15, wall_h + 0.02, beam_t * 1.15,
                ox=sx * (wall_w * 0.5),
                oy=base_h,
                oz=sz * (wall_d * 0.5),
            )
    # 前后立面：2 根中间穿斗柱 + 3 条横梁（踢脚、腰枋、檐枋）形成井字/田字
    for sz in (-1.0, 1.0):
        z_pos = sz * (wall_d * 0.5 + 0.015)
        for ix in (-0.36, 0.36):
            m.box_grounded(timber, beam_t, wall_h, beam_d, ox=ix, oy=base_h, oz=z_pos)
        for hy in (base_h + 0.04, base_h + wall_h * 0.52, base_h + wall_h - 0.03):
            m.box_centered(timber, wall_w + 0.06, beam_t * 0.9, beam_d, cx=0.0, cy=hy, cz=z_pos)

    # 左右山墙：中间立柱 + 腰枋 + 檐枋 + 三角山尖竖柱
    for sx in (-1.0, 1.0):
        x_pos = sx * (wall_w * 0.5 + 0.015)
        m.box_grounded(timber, beam_d, wall_h + 0.56, beam_t, ox=x_pos, oy=base_h, oz=0.0)
        for hy in (base_h + 0.04, base_h + wall_h * 0.52, base_h + wall_h - 0.03):
            m.box_centered(timber, beam_d, beam_t * 0.9, wall_d + 0.06, cx=x_pos, cy=hy, cz=0.0)

    # 4. 正面内凹双开深色木门（在 door_x 位置）
    door_w, door_h = 0.58, 0.84
    door_z = wall_d * 0.5 + 0.01
    # 门框外沿
    m.box_grounded(timber, door_w + 0.12, door_h + 0.08, 0.075, ox=door_x, oy=base_h, oz=door_z)
    # 略微内缩的双扇深色木门板（用中缝留出凹感）
    door_panel_color = palette["chuanxi_pillar"]
    m.box_grounded(door_panel_color, door_w * 0.45, door_h - 0.02, 0.04, ox=door_x - door_w * 0.24, oy=base_h + 0.01, oz=door_z - 0.018)
    m.box_grounded(door_panel_color, door_w * 0.45, door_h - 0.02, 0.04, ox=door_x + door_w * 0.24, oy=base_h + 0.01, oz=door_z - 0.018)
    # 门环小铜点
    finial = palette["chuanxi_finial"]
    m.box_centered(finial, 0.035, 0.035, 0.03, cx=door_x - 0.06, cy=base_h + 0.42, cz=door_z + 0.02)
    m.box_centered(finial, 0.035, 0.035, 0.03, cx=door_x + 0.06, cy=base_h + 0.42, cz=door_z + 0.02)

    # 5. 「田字」木格窗框（正面右侧 1 扇 + 侧面 1 扇 + 背面 1 扇）
    win_y = base_h + wall_h * 0.58
    _add_window_tianzi(m, timber, paper, cx=0.72, cy=win_y, cz=wall_d * 0.5, w=0.44, h=0.40, axis="z", sign=1.0)
    _add_window_tianzi(m, timber, paper, cx=wall_w * 0.5, cy=win_y, cz=0.0, w=0.48, h=0.40, axis="x", sign=1.0)
    _add_window_tianzi(m, timber, paper, cx=0.0, cy=win_y, cz=-wall_d * 0.5, w=0.52, h=0.40, axis="z", sign=-1.0)

    # 6. 小青瓦深出檐双坡屋顶（明显探出墙体、有厚度、四角微翘、正脊凸起）
    eave_y = base_h + wall_h - 0.06
    _add_gabled_roof(
        m, rng, tile_colors, ridge, timber,
        half_x=wall_w * 0.5 + 0.36,
        half_z=wall_d * 0.5 + 0.38,
        eave_y=eave_y,
        ridge_y=ridge_y,
        thick=0.09,
        corner_lift=0.14,
    )

    # 7. 独立子节点 lanterns：檐下挂 2 盏暗朱红小灯笼
    lanterns = NodeGroup(name="lanterns")
    _add_lantern(lanterns, "Lantern_Left", x=-0.78, y=eave_y - 0.04, z=wall_d * 0.5 + 0.25, timber=timber, lantern_red=lantern_red)
    _add_lantern(lanterns, "Lantern_Right", x=0.06, y=eave_y - 0.04, z=wall_d * 0.5 + 0.25, timber=timber, lantern_red=lantern_red)
    group.add(lanterns)

    return group
