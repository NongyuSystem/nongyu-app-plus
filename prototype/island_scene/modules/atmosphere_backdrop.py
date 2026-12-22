"""
远景氛围幕布模块（AtmosphereBackdrop）—— 完全独立，不修改主岛底座、建筑与水流。

包含子组：
1. CloudSea：主岛下方偏远处的 2 层柔和圆润低模云海（平滑着色、无阴影），
   让瀑布末端在视觉上自然落入云海，并支持极缓慢横向漂移。
2. DistantIslets：主岛斜后方远景处 4 座不对称对角构图的极简浮空尖峰小岛
   （低饱和雾化色板 + 配合 Filament 距离雾形成低对比度剪影）。
3. SkyBirds：相反高空区域的 6 只极简 V 字折面低模飞鸟，暴露左右翅子节点供轻轻扇翅与弧形滑翔。
4. DriftingLeaves：少量随风斜飘的金黄色低模银杏碎叶（严格克制 8 片，保持呼吸感）。
"""
from __future__ import annotations

import math

from palette import MaterialColor
from rng import SeededRng
from scene_core import NodeGroup


def _build_cloud_sea(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    group = NodeGroup(name="CloudSea")
    mat = palette["cloud_sea_soft"]

    # 两层错落分布的柔和圆润云海（主岛底锥尖约 y=-5.1，瀑布末端在云海上沿淡入）
    layers = [
        # (name, y, z, x_positions, base_rx, base_ry, base_rz)
        (
            "CloudSeaLayer_Back",
            -4.95,
            -4.65,
            (-8.8, -5.8, -2.9, -0.1, 2.8, 5.7, 8.6),
            2.45,
            1.28,
            1.85,
        ),
        (
            "CloudSeaLayer_Front",
            -5.85,
            -2.45,
            (-7.9, -4.7, -1.6, 1.5, 4.5, 7.6),
            2.65,
            1.38,
            1.95,
        ),
    ]
    for layer_name, ly, lz, xs, brx, bry, brz in layers:
        layer = NodeGroup(name=layer_name)
        m = layer.mesh
        for i, cx in enumerate(xs):
            jx = cx + rng.range(-0.35, 0.35)
            jy = ly + rng.range(-0.28, 0.34)
            jz = lz + rng.range(-0.45, 0.45)
            sc = rng.range(0.84, 1.24)
            m.smooth_ellipsoid(
                mat,
                jx,
                jy,
                jz,
                brx * sc,
                bry * rng.range(0.82, 1.18),
                brz * sc,
                rings=9,
                segs=12,
            )
            # 每个主团上叠 1 个偏心小云肩，打破规则馒头排布
            m.smooth_ellipsoid(
                mat,
                jx + rng.range(-0.85, 0.85),
                jy + rng.range(0.22, 0.55),
                jz + rng.range(-0.28, 0.28),
                brx * sc * 0.58,
                bry * 0.72,
                brz * sc * 0.58,
                rings=8,
                segs=10,
            )
        group.add(layer)
    return group


def _add_mini_spire(
    m,
    rng: SeededRng,
    rock_mat: MaterialColor,
    grass_mat: MaterialColor,
    ox: float,
    oy: float,
    oz: float,
    radius: float,
    depth: float,
    segs: int = 6,
) -> None:
    """极简浮空尖峰小岩岛（扁平草顶 + 下收不规则多面体岩锥）。"""
    phase = rng.range(0.0, math.tau)
    top_pts = []
    rim_pts = []
    for s in range(segs):
        a = (s / segs) * math.tau + phase
        jr = rng.range(0.76, 1.22)
        ca, sa = math.cos(a), math.sin(a)
        top_pts.append((ox + ca * radius * jr, oy, oz + sa * radius * jr * 0.86))
        rim_pts.append((ox + ca * radius * jr * 0.92, oy - depth * 0.16, oz + sa * radius * jr * 0.80))

    top_center = (ox, oy + radius * 0.16, oz)
    tip = (ox + rng.range(-0.12, 0.12) * radius, oy - depth, oz + rng.range(-0.12, 0.12) * radius)
    for s in range(segs):
        ns = (s + 1) % segs
        # 草顶小丘
        m.tri(grass_mat, top_center, top_pts[ns], top_pts[s])
        # 草边厚沿
        m.quad(grass_mat, top_pts[s], rim_pts[s], rim_pts[ns], top_pts[ns])
        # 下收尖峰岩底
        m.tri(rock_mat, rim_pts[s], tip, rim_pts[ns])


def _build_distant_islets(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    group = NodeGroup(name="DistantIslets")
    rock = palette["islet_haze_rock"]
    grass = palette["islet_haze_grass"]

    # 对角不对称构图：右上高处双峰小岛 + 左下/右下/左上远景微型浮空岩岛
    specs = [
        # (name, x, y, z, radius, depth, twin_peak)
        ("DistantIslet_NE_Twin", 5.85, 2.35, -13.5, 1.15, 2.65, True),
        ("DistantIslet_SW", -6.25, -1.55, -12.2, 0.95, 2.25, False),
        ("DistantIslet_SE", 5.25, -3.15, -15.6, 0.72, 1.85, False),
        ("DistantIslet_NW", -6.85, 1.85, -16.8, 0.78, 1.95, False),
    ]
    for name, x, y, z, rad, dep, twin in specs:
        node = NodeGroup(name=name)
        _add_mini_spire(node.mesh, rng, rock, grass, x, y, z, rad, dep, segs=6)
        if twin:
            _add_mini_spire(
                node.mesh,
                rng,
                rock,
                grass,
                x + rad * 0.92,
                y - rad * 0.28,
                z - 0.85,
                rad * 0.62,
                dep * 0.68,
                segs=5,
            )
        group.add(node)
    return group


def _build_sky_birds(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    group = NodeGroup(name="SkyBirds")
    mat = palette["sky_bird_dark"]

    # 6 只极简 V 字折面低模飞鸟，位于日轮相反一侧（右上高空）
    coords = [
        (2.15, 6.25, -5.80, 1.48),
        (2.95, 6.75, -6.20, 1.24),
        (3.55, 6.05, -5.45, 1.38),
        (4.15, 6.55, -6.65, 1.12),
        (1.65, 6.95, -6.85, 1.04),
        (4.65, 5.85, -5.95, 1.18),
    ]
    for idx, (x, y, z, sc) in enumerate(coords, start=1):
        bird = NodeGroup(
            name=f"SkyBird_0{idx}",
            translation=(x, y, z),
            scale=(sc, sc, sc),
        )
        # 左翅（绕 X=0 轴线旋转扇翅）
        wl = NodeGroup(name=f"SkyBird_0{idx}_WingL")
        wl.mesh.tri(mat, (0.0, 0.0, 0.09), (-0.32, 0.11, -0.02), (0.0, 0.0, -0.11))
        wl.mesh.tri(mat, (0.0, 0.0, -0.11), (-0.32, 0.11, -0.02), (0.0, 0.0, 0.09))
        # 右翅
        wr = NodeGroup(name=f"SkyBird_0{idx}_WingR")
        wr.mesh.tri(mat, (0.0, 0.0, 0.09), (0.0, 0.0, -0.11), (0.32, 0.11, -0.02))
        wr.mesh.tri(mat, (0.0, 0.0, -0.11), (0.0, 0.0, 0.09), (0.32, 0.11, -0.02))
        bird.add(wl)
        bird.add(wr)
        group.add(bird)
    return group


def _build_drifting_leaves(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    group = NodeGroup(name="DriftingLeaves")
    mat = palette["atmosphere_ginkgo_leaf"]
    # 严格克制 8 片金黄银杏碎叶，分布在边角与斜向气流路径上
    coords = [
        (-4.65, 1.85, -0.45),
        (-3.55, 0.35, 1.25),
        (-2.25, -1.95, 1.65),
        (3.85, 2.15, -0.35),
        (4.45, -0.65, 0.85),
        (2.85, -2.55, 1.15),
        (-5.15, -2.95, -0.85),
        (1.95, 3.25, -1.45),
    ]
    for idx, (x, y, z) in enumerate(coords, start=1):
        leaf = NodeGroup(
            name=f"DriftingLeaf_0{idx}",
            translation=(x, y, z),
            rotation_x=rng.range(0.0, math.tau),
            rotation_y=rng.range(0.0, math.tau),
            rotation_z=rng.range(0.0, math.tau),
        )
        # 极小菱形双面银杏碎叶
        a, b, c, d = (0.0, 0.0, 0.09), (0.075, 0.0, -0.02), (0.0, 0.0, -0.06), (-0.075, 0.0, -0.02)
        leaf.mesh.quad(mat, a, b, c, d)
        leaf.mesh.quad(mat, d, c, b, a)
        group.add(leaf)
    return group


def create_atmosphere_backdrop(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    """返回完全独立的远景氛围幕布容器（3D 云海与远景小岛已移至 2D Compose 层，避免光照随旋转闪烁）。"""
    root = NodeGroup(name="AtmosphereBackdrop")
    root.add(_build_sky_birds(rng.fork(3), palette))
    root.add(_build_drifting_leaves(rng.fork(4), palette))
    return root
