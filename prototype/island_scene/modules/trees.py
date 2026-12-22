"""
树木模块（Trees：银杏树与高山榕）。

契约：
- 每个工厂函数遵守局部原点 (0, 0, 0) 严格位于树根底部中心（enforce_bottom_origin=True）。
- 接收 scale / seed / color_variant 参数，保证每次调用形态略有不同且可确定性复现。
"""
import math

from palette import MaterialColor, register_palette_variants
from rng import SeededRng
from scene_core import MeshBuilder, NodeGroup
from terrain import sample_mesh_ground_y


def _add_perturbed_puff(
    mesh: MeshBuilder,
    rng: SeededRng,
    color: MaterialColor,
    cx: float,
    cy: float,
    cz: float,
    rx: float,
    ry: float,
    rz: float,
    segs: int = 7,
    jitter: float = 0.18,
    flat_bottom: float = 0.72,
) -> None:
    """低面数扰动多面体簇团（可压扁底面），呈现Crisp纸艺折面树冠。"""
    phase = rng.range(0.0, math.tau)
    mid_ring: list[tuple[float, float, float]] = []
    upper_ring: list[tuple[float, float, float]] = []
    lower_ring: list[tuple[float, float, float]] = []

    for i in range(segs):
        a = (i / segs) * math.tau + phase
        jr = 1.0 + rng.range(-jitter, jitter)
        ca, sa = math.cos(a), math.sin(a)
        lower_ring.append((
            cx + ca * rx * 0.78 * jr,
            cy - ry * flat_bottom + rng.range(-ry * 0.12, ry * 0.08),
            cz + sa * rz * 0.78 * jr,
        ))
        mid_ring.append((
            cx + ca * rx * 1.02 * jr,
            cy + rng.range(-ry * 0.12, ry * 0.12),
            cz + sa * rz * 1.02 * jr,
        ))
        upper_ring.append((
            cx + ca * rx * 0.64 * (1.0 + rng.range(-jitter, jitter)),
            cy + ry * 0.62 + rng.range(-ry * 0.08, ry * 0.10),
            cz + sa * rz * 0.64 * (1.0 + rng.range(-jitter, jitter)),
        ))

    top_pt = (cx + rng.range(-rx * 0.12, rx * 0.12), cy + ry * 0.96, cz + rng.range(-rz * 0.12, rz * 0.12))
    bot_pt = (cx + rng.range(-rx * 0.08, rx * 0.08), cy - ry * (flat_bottom + 0.12), cz + rng.range(-rz * 0.08, rz * 0.08))

    for i in range(segs):
        j = (i + 1) % segs
        mesh.quad(color, lower_ring[i], mid_ring[i], mid_ring[j], lower_ring[j])
        mesh.quad(color, mid_ring[i], upper_ring[i], upper_ring[j], mid_ring[j])
        mesh.tri(color, top_pt, upper_ring[j], upper_ring[i])
        mesh.tri(color, bot_pt, lower_ring[i], lower_ring[j])


def _add_angled_branch(
    mesh: MeshBuilder,
    color: MaterialColor,
    start: tuple[float, float, float],
    end: tuple[float, float, float],
    r_bot: float,
    r_top: float,
    segs: int = 5,
) -> None:
    """在两点间构建粗壮斜向枝干（极低面数棱柱）。"""
    dx, dy, dz = end[0] - start[0], end[1] - start[1], end[2] - start[2]
    ln = math.sqrt(dx * dx + dy * dy + dz * dz)
    if ln < 1e-4:
        return
    ux, uy, uz = dx / ln, dy / ln, dz / ln
    # 构造垂直正交基
    ref = (0.0, 0.0, 1.0) if abs(uy) > 0.85 else (0.0, 1.0, 0.0)
    vx = uy * ref[2] - uz * ref[1]
    vy = uz * ref[0] - ux * ref[2]
    vz = ux * ref[1] - uy * ref[0]
    vl = math.sqrt(vx * vx + vy * vy + vz * vz)
    vx, vy, vz = vx / vl, vy / vl, vz / vl
    wx = uy * vz - uz * vy
    wy = uz * vx - ux * vz
    wz = ux * vy - uy * vx

    b_pts, t_pts = [], []
    for i in range(segs):
        a = (i / segs) * math.tau
        ca, sa = math.cos(a), math.sin(a)
        ox, oy, oz = vx * ca + wx * sa, vy * ca + wy * sa, vz * ca + wz * sa
        b_pts.append((start[0] + ox * r_bot, start[1] + oy * r_bot, start[2] + oz * r_bot))
        t_pts.append((end[0] + ox * r_top, end[1] + oy * r_top, end[2] + oz * r_top))

    for i in range(segs):
        j = (i + 1) % segs
        mesh.quad(color, b_pts[i], t_pts[i], t_pts[j], b_pts[j])
    mesh.tri(color, end, t_pts[1], t_pts[0])


def create_ginkgo_tree(
    name: str,
    palette: dict[str, MaterialColor],
    scale: float = 1.0,
    seed: int = 101,
    color_variant: int = 0,
) -> NodeGroup:
    """
    银杏树：修长挺拔灰褐主干 + 5 簇自下而上逐渐收窄的宝塔状扰动多面体簇团（保留透气缝隙）。
    配色：明黄 / 姜黄 / 浅琥珀微色差。
    """
    rng = SeededRng(seed)
    bark = palette["bark_ginkgo"]
    golds = [
        palette["ginkgo_gold"],
        palette["ginkgo_bright"],
        palette["ginkgo_amber"],
    ]

    tree = NodeGroup(name=name, enforce_bottom_origin=True, scale=(scale, scale, scale))
    m = tree.mesh

    # 1. 修长挺拔、仅极轻微倾斜的主干（上细下粗，两段微弯）
    trunk_h = rng.range(1.45, 1.72)
    lean_x = rng.range(-0.07, 0.07)
    lean_z = rng.range(-0.07, 0.07)
    mid_pt = (lean_x * 0.45, trunk_h * 0.46, lean_z * 0.45)
    top_pt = (lean_x, trunk_h * 0.92, lean_z)
    m.cyl_grounded(bark, r_bot=0.11, r_top=0.075, height=trunk_h * 0.48, segs=6, oy=0.0)
    _add_angled_branch(m, bark, (0.0, trunk_h * 0.44, 0.0), top_pt, r_bot=0.075, r_top=0.032, segs=6)
    _ = mid_pt

    # 2. 宝塔形 5 簇分层树冠（自下而上逐渐收窄，簇团略微扁平并保留透气缝隙）
    tiers = [
        # (y_ratio, rx, ry, rz, offset_amp)
        (0.46, 0.56, 0.20, 0.54, 0.09),
        (0.62, 0.47, 0.19, 0.45, 0.08),
        (0.77, 0.37, 0.17, 0.36, 0.07),
        (0.91, 0.27, 0.16, 0.26, 0.05),
        (1.04, 0.17, 0.17, 0.17, 0.03),
    ]
    for idx, (yr, rx, ry, rz, off) in enumerate(tiers):
        col = golds[(idx + color_variant) % len(golds)]
        ox = lean_x * yr + rng.range(-off, off)
        oz = lean_z * yr + rng.range(-off, off)
        _add_perturbed_puff(
            m, rng, col,
            cx=ox, cy=trunk_h * yr, cz=oz,
            rx=rx * rng.range(0.92, 1.08),
            ry=ry * rng.range(0.90, 1.12),
            rz=rz * rng.range(0.92, 1.08),
            segs=7,
            jitter=0.18,
            flat_bottom=0.65,
        )

    return tree


def create_banyan_tree(
    name: str,
    palette: dict[str, MaterialColor],
    scale: float = 1.0,
    seed: int = 202,
    color_variant: int = 0,
) -> NodeGroup:
    """
    高山榕：粗壮敦实主干 + 扩张板根 + 2~3 斜向主枝 + 极细气生根 + 4~6 块宽大压扁大伞状华盖。
    配色：深翠绿 / 墨绿为主，顶层向阳块略提亮为暖橄榄绿。
    """
    rng = SeededRng(seed)
    bark = palette["bark_banyan"]
    canopy_lower = [palette["banyan_deep"], palette["banyan_mid"]]
    canopy_top = palette["banyan_olive"]

    tree = NodeGroup(name=name, enforce_bottom_origin=True, scale=(scale, scale, scale))
    m = tree.mesh

    # 1. 粗壮敦实主干
    trunk_h = rng.range(0.95, 1.15)
    m.cyl_grounded(bark, r_bot=0.22, r_top=0.14, height=trunk_h, segs=7, oy=0.0)

    # 2. 底部扩张板根（3~4 道向外扎地）
    root_count = rng.int_range(3, 4)
    base_ang = rng.range(0.0, math.tau)
    for i in range(root_count):
        a = base_ang + (i / root_count) * math.tau + rng.range(-0.22, 0.22)
        rx, rz = math.cos(a), math.sin(a)
        _add_angled_branch(
            m, bark,
            start=(rx * 0.14, 0.34, rz * 0.14),
            end=(rx * 0.38, 0.035, rz * 0.38),
            r_bot=0.075, r_top=0.045, segs=4,
        )

    # 3. 2~3 根粗壮斜向主枝 + 1~2 根极细气生根
    branch_count = rng.int_range(2, 3)
    branch_tips: list[tuple[float, float, float]] = []
    b_ang = rng.range(0.0, math.tau)
    for i in range(branch_count):
        a = b_ang + (i / branch_count) * math.tau + rng.range(-0.28, 0.28)
        reach = rng.range(0.46, 0.64)
        bx, bz = math.cos(a) * reach, math.sin(a) * reach
        by = trunk_h + rng.range(0.22, 0.36)
        _add_angled_branch(
            m, bark,
            start=(math.cos(a) * 0.06, trunk_h * 0.68, math.sin(a) * 0.06),
            end=(bx, by, bz),
            r_bot=0.085, r_top=0.052, segs=5,
        )
        branch_tips.append((bx, by, bz))
        # 气生根（细柱从主枝下垂至地面附近）
        if i < 2:
            ax, az = bx * 0.78, bz * 0.78
            drop_h = by * 0.88
            m.cyl_grounded(bark, r_bot=0.015, r_top=0.018, height=drop_h, segs=4, ox=ax, oy=0.0, oz=az)

    # 4. 宽大压扁大伞状华盖（5 块低面数重叠圆盘簇）
    for idx, tip in enumerate(branch_tips):
        col = canopy_lower[(idx + color_variant) % len(canopy_lower)]
        _add_perturbed_puff(
            m, rng, col,
            cx=tip[0] * 1.05, cy=tip[1] + 0.14, cz=tip[2] * 1.05,
            rx=rng.range(0.56, 0.72),
            ry=rng.range(0.22, 0.30),
            rz=rng.range(0.54, 0.68),
            segs=7,
            jitter=0.16,
            flat_bottom=0.78,
        )

    # 中央主冠层（最宽最厚）
    _add_perturbed_puff(
        m, rng, canopy_lower[color_variant % len(canopy_lower)],
        cx=rng.range(-0.08, 0.08), cy=trunk_h + 0.34, cz=rng.range(-0.08, 0.08),
        rx=rng.range(0.76, 0.88),
        ry=rng.range(0.26, 0.32),
        rz=rng.range(0.72, 0.86),
        segs=8,
        jitter=0.15,
        flat_bottom=0.78,
    )

    # 顶层向阳暖橄榄绿华盖块
    _add_perturbed_puff(
        m, rng, canopy_top,
        cx=rng.range(-0.14, 0.14), cy=trunk_h + 0.56, cz=rng.range(-0.14, 0.14),
        rx=rng.range(0.54, 0.66),
        ry=rng.range(0.22, 0.28),
        rz=rng.range(0.50, 0.64),
        segs=7,
        jitter=0.17,
        flat_bottom=0.70,
    )

    return tree


def create_trees_group(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    """返回独立 Trees 容器：10 棵银杏与高山榕（各异种子/比例/配色微差），严格贴合低模地形。"""
    group = NodeGroup(name="Trees")
    placements = [
        # 东侧 / 前右银杏林（5 棵，暖金秋色错落）
        ("Ginkgo_01", "ginkgo", 2.15, 0.95, 0.78),
        ("Ginkgo_02", "ginkgo", 2.95, 0.35, 0.86),
        ("Ginkgo_03", "ginkgo", 2.55, 1.65, 0.68),
        ("Ginkgo_04", "ginkgo", 1.75, 1.95, 0.62),
        ("Ginkgo_05", "ginkgo", 3.35, -0.45, 0.72),
        # 后山 / 西坡高山榕群（5 棵，深翠墨绿华盖）
        ("Banyan_01", "banyan", -2.95, -1.05, 0.72),
        ("Banyan_02", "banyan", 1.65, -2.35, 0.66),
        ("Banyan_03", "banyan", 0.35, -2.85, 0.62),
        ("Banyan_04", "banyan", -2.55, -2.15, 0.64),
        ("Banyan_05", "banyan", -3.45, 0.15, 0.58),
    ]
    for idx, (name, kind, x, z, sc) in enumerate(placements):
        node_seed = rng.int_range(1000, 99999)
        node = (
            create_ginkgo_tree(name, palette, scale=sc, seed=node_seed, color_variant=idx)
            if kind == "ginkgo"
            else create_banyan_tree(name, palette, scale=sc, seed=node_seed, color_variant=idx)
        )
        node.translation = (x, sample_mesh_ground_y(x, z, sink=0.06), z)
        node.rotation_y = rng.range(0.0, math.tau)
        group.add(node)
    return group
