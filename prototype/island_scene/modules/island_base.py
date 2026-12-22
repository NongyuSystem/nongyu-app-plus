"""
主岛底座模块（IslandBase）—— 三层低多边形程序化结构。

结构契约：
1. 顶部草皮层：略微向外凸出包边；中心建筑区顶面严格保持 Y = 0.0 平整。
2. 中间泥土层：相对草皮层向内收窄，衔接草皮下沿与底部岩群。
3. 底部岩底：由 3 块高低错落、粗细不一的不规则多面体岩柱拼合（抛弃单一对称尖锥）。
4. 附属碎石：在主岛周围生成 3 块大小与倾角各异的悬浮小石块，作为独立子节点返回。
"""
import math

from palette import MaterialColor, register_palette_variants
from rng import SeededRng
from scene_core import MeshBuilder, NodeGroup
from terrain import (
    DEFAULT_STREAM_PATH,
    WaterOutlet,
    register_island_triangle,
    register_terrain_triangle,
    reset_island_triangles,
    reset_terrain_triangles,
    sample_ground_y,
    sample_stream_point,
    sample_stream_tangent,
    set_water_outlet,
    stream_channel_depression,
)


def _make_perturbed_ring(
    rng: SeededRng,
    segs: int,
    base_r: float,
    base_y: float,
    cx: float = 0.0,
    cz: float = 0.0,
    radial_jitter: float = 0.0,
    y_jitter: float = 0.0,
    phase: float = 0.0,
    ellip_x: float = 1.0,
    ellip_z: float = 1.0,
) -> list[tuple[float, float, float]]:
    pts: list[tuple[float, float, float]] = []
    for i in range(segs):
        a = (i / segs) * math.tau + phase
        r = base_r + rng.range(-radial_jitter, radial_jitter)
        y = base_y + rng.range(-y_jitter, y_jitter)
        pts.append((
            cx + math.cos(a) * r * ellip_x,
            y,
            cz + math.sin(a) * r * ellip_z,
        ))
    return pts


def _connect_rings_faceted(
    mesh: MeshBuilder,
    rng: SeededRng,
    top_ring: list[tuple[float, float, float]],
    bot_ring: list[tuple[float, float, float]],
    colors: list[MaterialColor],
) -> None:
    """用带微色差的独立三角面连接上下两圈顶点（保持 CCW 外法线）。"""
    segs = len(top_ring)
    for i in range(segs):
        j = (i + 1) % segs
        # 对角线分成两个独立三角面，各自取轻微明度波动色，强化低模块面感
        c1 = colors[rng.int_range(0, len(colors) - 1)]
        c2 = colors[rng.int_range(0, len(colors) - 1)]
        mesh.tri(c1, bot_ring[i], top_ring[i], top_ring[j])
        mesh.tri(c2, bot_ring[i], top_ring[j], bot_ring[j])


def _cap_ring_faceted(
    mesh: MeshBuilder,
    rng: SeededRng,
    ring: list[tuple[float, float, float]],
    center: tuple[float, float, float],
    colors: list[MaterialColor],
    upward: bool,
) -> None:
    segs = len(ring)
    for i in range(segs):
        j = (i + 1) % segs
        c = colors[rng.int_range(0, len(colors) - 1)]
        if upward:
            mesh.tri(c, center, ring[j], ring[i])
        else:
            mesh.tri(c, center, ring[i], ring[j])


def _build_rock_pillar(
    mesh: MeshBuilder,
    rng: SeededRng,
    cx: float,
    cz: float,
    top_y: float,
    height: float,
    r_top: float,
    r_mid: float,
    r_bot: float,
    segs: int,
    rock_colors: list[MaterialColor],
) -> None:
    """构建单块不规则多面体岩柱（嵌入泥土层向下延伸）。"""
    phase = rng.range(0.0, math.tau)
    ellip_x = rng.range(0.86, 1.16)
    ellip_z = rng.range(0.84, 1.15)
    drift_x = rng.range(-0.22, 0.22)
    drift_z = rng.range(-0.22, 0.22)

    ring_top = _make_perturbed_ring(
        rng, segs, r_top, top_y,
        cx=cx, cz=cz,
        radial_jitter=r_top * 0.16, y_jitter=0.06,
        phase=phase, ellip_x=ellip_x, ellip_z=ellip_z,
    )
    ring_mid = _make_perturbed_ring(
        rng, segs, r_mid, top_y - height * 0.44,
        cx=cx + drift_x * 0.55, cz=cz + drift_z * 0.55,
        radial_jitter=r_mid * 0.24, y_jitter=0.14,
        phase=phase + rng.range(-0.18, 0.18), ellip_x=ellip_x, ellip_z=ellip_z,
    )
    ring_bot = _make_perturbed_ring(
        rng, segs, r_bot, top_y - height * 0.86,
        cx=cx + drift_x, cz=cz + drift_z,
        radial_jitter=r_bot * 0.26, y_jitter=0.16,
        phase=phase + rng.range(-0.25, 0.25), ellip_x=ellip_x, ellip_z=ellip_z,
    )
    tip = (
        cx + drift_x * 1.18 + rng.range(-0.16, 0.16),
        top_y - height,
        cz + drift_z * 1.18 + rng.range(-0.16, 0.16),
    )

    _connect_rings_faceted(mesh, rng, ring_top, ring_mid, rock_colors)
    _connect_rings_faceted(mesh, rng, ring_mid, ring_bot, rock_colors)
    _cap_ring_faceted(mesh, rng, ring_bot, tip, rock_colors, upward=False)
    _cap_ring_faceted(mesh, rng, ring_top, (cx, top_y, cz), rock_colors, upward=True)


def _create_floating_rock(
    name: str,
    rng: SeededRng,
    radius: float,
    thickness: float,
    rock_colors: list[MaterialColor],
    grass_colors: list[MaterialColor],
    with_grass_cap: bool,
) -> NodeGroup:
    """
    生成独立的不规则悬浮小石块节点（原点位于石块几何中心，方便后续上下浮动与自转动画）。
    """
    node = NodeGroup(name=name)
    segs = rng.int_range(6, 7)
    phase = rng.range(0.0, math.tau)
    ex = rng.range(0.82, 1.24)
    ez = rng.range(0.80, 1.22)

    top_ring = _make_perturbed_ring(
        rng, segs, radius, thickness * 0.34,
        radial_jitter=radius * 0.20, y_jitter=0.04,
        phase=phase, ellip_x=ex, ellip_z=ez,
    )
    mid_ring = _make_perturbed_ring(
        rng, segs, radius * 0.88, -thickness * 0.08,
        radial_jitter=radius * 0.24, y_jitter=0.06,
        phase=phase + 0.18, ellip_x=ex, ellip_z=ez,
    )
    bot_tip = (rng.range(-0.08, 0.08), -thickness * 0.82, rng.range(-0.08, 0.08))

    _connect_rings_faceted(node.mesh, rng, top_ring, mid_ring, rock_colors)
    _cap_ring_faceted(node.mesh, rng, mid_ring, bot_tip, rock_colors, upward=False)

    if with_grass_cap:
        cap_top = _make_perturbed_ring(
            rng, segs, radius * 1.06, thickness * 0.56,
            radial_jitter=radius * 0.14, y_jitter=0.02,
            phase=phase, ellip_x=ex, ellip_z=ez,
        )
        _connect_rings_faceted(node.mesh, rng, cap_top, top_ring, grass_colors)
        _cap_ring_faceted(node.mesh, rng, cap_top, (0.0, thickness * 0.58, 0.0), grass_colors, upward=True)
    else:
        _cap_ring_faceted(node.mesh, rng, top_ring, (0.0, thickness * 0.42, 0.0), rock_colors, upward=True)

    return node


def create_island_base(
    rng: SeededRng,
    palette: dict[str, MaterialColor],
    stream_path: tuple[tuple[float, float], ...] | None = DEFAULT_STREAM_PATH,
) -> NodeGroup:
    """
    返回独立的主岛底座容器（三层结构 + 3 块不规则岩柱 + 3 块独立悬浮碎石子节点）。
    支持可选 stream_path 参数：沿路径轻微下凹河床并露出暗色泥土/鹅卵石边坡；
    其余中心建筑区顶面严格保持 Y = 0.0 平面。
    """
    grass_colors = register_palette_variants(palette, "grass_fresh", (-0.03, 0.0, 0.03))
    soil_colors = register_palette_variants(palette, "soil_warm", (-0.035, -0.01, 0.015, 0.04))
    rock_colors = register_palette_variants(palette, "rock_slate", (-0.05, -0.02, 0.01, 0.04))

    group = NodeGroup(name="IslandBase")
    segs = 14
    base_phase = rng.range(0.0, math.tau)

    # 共享的径向轮廓扰动，确保草皮包边、下沿与泥土层轮廓自然咬合
    contour_radii = [
        4.70 + rng.range(-0.34, 0.34) + 0.18 * math.sin(i * 1.7 + base_phase)
        for i in range(segs)
    ]

    def contour_ring(scale: float, y: float, y_jitter: float = 0.0, radial_jitter: float = 0.0, stretch_x: float = 1.04, stretch_z: float = 0.94):
        pts: list[tuple[float, float, float]] = []
        for i in range(segs):
            a = (i / segs) * math.tau + base_phase
            r = contour_radii[i] * scale + rng.range(-radial_jitter, radial_jitter)
            yy = y + (rng.range(-y_jitter, y_jitter) if y_jitter > 0.0 else 0.0)
            pts.append((math.cos(a) * r * stretch_x, yy, math.sin(a) * r * stretch_z))
        return pts

    # 1. 顶部草皮层（外圈略微向外凸出包边；并在 stream_path 悬崖出口处自然下凹形成出水豁口）
    grass_top_ring = contour_ring(scale=1.00, y=0.0, y_jitter=0.0)
    if stream_path is not None:
        grass_top_ring = [
            (x, y - stream_channel_depression(x, z, stream_path, half_width=0.74, depth=0.15), z)
            for (x, y, z) in grass_top_ring
        ]
    grass_lip_out = contour_ring(scale=1.045, y=-0.26, y_jitter=0.06, radial_jitter=0.06)
    if stream_path is not None:
        grass_lip_out = [
            (x, y - stream_channel_depression(x, z, stream_path, half_width=0.74, depth=0.10), z)
            for (x, y, z) in grass_lip_out
        ]
    grass_lip_bot = contour_ring(scale=0.97, y=-0.56, y_jitter=0.11, radial_jitter=0.08)

    def terrain_ring(scale: float, jitter_y: float = 0.0) -> list[tuple[float, float, float]]:
        pts: list[tuple[float, float, float]] = []
        for i in range(segs):
            a = (i / segs) * math.tau + base_phase
            r = contour_radii[i] * scale
            x = math.cos(a) * r * 1.04
            z = math.sin(a) * r * 0.94
            h = sample_ground_y(x, z)
            if stream_path is not None:
                h -= stream_channel_depression(x, z, stream_path, half_width=0.72, depth=0.14)
            # 仅对明显的山坡区加微弱低模起伏，平坦建筑区严格保持 Y = 0.0
            if h > 0.06 and jitter_y > 0.0:
                h += rng.range(-jitter_y, jitter_y)
            pts.append((x, h, z))
        return pts

    def terrain_facet_color(a, b, c) -> MaterialColor:
        _ = (a, b, c)
        # 统一保持柔和低模草皮微色差（不在粗径向大三角上硬涂灰色，避免图一/图二的锯齿大灰块）
        return grass_colors[rng.int_range(0, len(grass_colors) - 1)]

    reset_terrain_triangles()
    inner_scales = [0.78, 0.56, 0.34, 0.16]
    rings = [grass_top_ring] + [terrain_ring(s, jitter_y=0.05) for s in inner_scales]
    for r_idx in range(len(rings) - 1):
        outer_r = rings[r_idx]
        inner_r = rings[r_idx + 1]
        for i in range(segs):
            j = (i + 1) % segs
            # CCW 向上法线
            a1, b1, c1 = outer_r[i], inner_r[i], outer_r[j]
            group.mesh.tri(terrain_facet_color(a1, b1, c1), a1, b1, c1)
            register_terrain_triangle(a1, b1, c1)
            a2, b2, c2 = outer_r[j], inner_r[i], inner_r[j]
            group.mesh.tri(terrain_facet_color(a2, b2, c2), a2, b2, c2)
            register_terrain_triangle(a2, b2, c2)

    center_pt = (0.0, sample_ground_y(0.0, 0.0), 0.0)
    innermost = rings[-1]
    for i in range(segs):
        j = (i + 1) % segs
        group.mesh.tri(
            terrain_facet_color(center_pt, innermost[j], innermost[i]),
            center_pt,
            innermost[j],
            innermost[i],
        )
        register_terrain_triangle(center_pt, innermost[j], innermost[i])

    _connect_rings_faceted(group.mesh, rng, grass_top_ring, grass_lip_out, grass_colors)
    _connect_rings_faceted(group.mesh, rng, grass_lip_out, grass_lip_bot, grass_colors)

    # 2. 中间泥土层（相对草皮层向内收窄）
    soil_top_ring = contour_ring(scale=0.90, y=-0.48, y_jitter=0.06, radial_jitter=0.07)
    soil_mid_ring = contour_ring(scale=0.78, y=-1.18, y_jitter=0.14, radial_jitter=0.14)
    soil_bot_ring = contour_ring(scale=0.58, y=-1.82, y_jitter=0.18, radial_jitter=0.18)

    # 草皮底缘向内收拢到泥土顶缘，形成立体包边阴影
    _connect_rings_faceted(group.mesh, rng, grass_lip_bot, soil_top_ring, soil_colors)
    _connect_rings_faceted(group.mesh, rng, soil_top_ring, soil_mid_ring, soil_colors)
    _connect_rings_faceted(group.mesh, rng, soil_mid_ring, soil_bot_ring, soil_colors)
    _cap_ring_faceted(group.mesh, rng, soil_bot_ring, (0.0, -1.92, 0.0), soil_colors, upward=False)

    # 3. 底部岩石底：3 块高低错落、粗细不一的不规则多面体岩柱拼合（无单一尖锥）
    pillar_specs = [
        # (cx, cz, top_y, height, r_top, r_mid, r_bot, segs)
        (-0.85, 0.35, -1.25, 3.85, 2.05, 1.55, 0.72, 7),  # 主岩柱（最深、最粗）
        (1.30, -0.58, -1.20, 2.95, 1.62, 1.18, 0.56, 6),  # 次岩柱（中高、偏右后）
        (0.72, 1.38, -1.18, 2.15, 1.28, 0.88, 0.42, 6),   # 副岩柱（最矮、偏右前）
    ]
    for idx, (cx, cz, top_y, h, rt, rm, rb, psegs) in enumerate(pillar_specs):
        _build_rock_pillar(
            group.mesh,
            rng.fork(100 + idx),
            cx=cx, cz=cz, top_y=top_y, height=h,
            r_top=rt, r_mid=rm, r_bot=rb,
            segs=psegs,
            rock_colors=rock_colors,
        )

    # 4. 附属悬浮碎石：3 块大小不同、倾斜角度各异的独立子节点
    satellite_specs = [
        ("FloatingRock_01", (-4.85, -1.75, 1.85), 0.56, 0.82, True, (0.18, 0.55, -0.22)),
        ("FloatingRock_02", (4.75, -1.20, -1.55), 0.44, 0.68, True, (-0.24, 1.20, 0.28)),
        ("FloatingRock_03", (2.65, -3.55, 2.75), 0.32, 0.52, False, (0.35, -0.80, 0.19)),
    ]
    for idx, (name, pos, rad, thick, has_cap, rot) in enumerate(satellite_specs):
        sat = _create_floating_rock(
            name=name,
            rng=rng.fork(200 + idx),
            radius=rad,
            thickness=thick,
            rock_colors=rock_colors,
            grass_colors=grass_colors,
            with_grass_cap=has_cap,
        )
        sat.translation = pos
        sat.rotation_x, sat.rotation_y, sat.rotation_z = rot
        group.add(sat)

    # 5. 底部垂藤与岩壁碎石装饰（挂在草皮包边下沿与土层交界处，避开溪流出口）
    vine_colors = [palette["banyan_deep"], palette["banyan_mid"], palette["banyan_olive"]]
    vines_group = NodeGroup(name="HangingVines")
    vm = vines_group.mesh
    sx_out, sz_out = (sample_stream_point(stream_path, 1.0) if stream_path is not None else (99.0, 99.0))
    vine_indices = [0, 2, 4, 6, 9, 11, 13]
    for v_idx, i in enumerate(vine_indices):
        px, py, pz = grass_lip_out[i]
        # 避开溪流出口附近，避免挡住瀑布
        if (px - sx_out) ** 2 + (pz - sz_out) ** 2 < 1.85:
            continue
        strand_count = rng.int_range(2, 3)
        for s in range(strand_count):
            jitter_x = rng.range(-0.22, 0.22)
            jitter_z = rng.range(-0.22, 0.22)
            vx, vz = px + jitter_x, pz + jitter_z
            total_len = rng.range(0.55, 1.38)
            segs_v = rng.int_range(3, 5)
            seg_h = total_len / segs_v
            cur_x, cur_y, cur_z = vx, py + 0.04, vz
            for k in range(segs_v):
                col = vine_colors[(v_idx + s + k) % len(vine_colors)]
                r_top = 0.036 * (1.0 - k / (segs_v + 1))
                r_bot = 0.036 * (1.0 - (k + 1) / (segs_v + 1))
                # 稍微贴合土层微向内收一点
                cur_x *= 0.992
                cur_z *= 0.992
                vm.cyl_grounded(col, r_bot=max(0.012, r_bot), r_top=max(0.016, r_top), height=seg_h, segs=4, ox=cur_x, oy=cur_y - seg_h, oz=cur_z)
                # 偶发垂叶小菱片
                if k % 2 == 1:
                    lw = rng.range(0.075, 0.115)
                    ly = cur_y - seg_h * 0.5
                    vm.tri(col, (cur_x, ly, cur_z), (cur_x + lw, ly - 0.05, cur_z + lw * 0.5), (cur_x + lw * 0.3, ly - 0.12, cur_z - lw * 0.4))
                    vm.tri(col, (cur_x, ly, cur_z), (cur_x + lw * 0.3, ly - 0.12, cur_z - lw * 0.4), (cur_x + lw, ly - 0.05, cur_z + lw * 0.5))
                cur_y -= seg_h

        # 在岩层与土层交界处贴附 1 块小碎石
        rock_x, rock_z = px * 0.80, pz * 0.80
        rock_y = rng.range(-1.75, -1.10)
        rc = rock_colors[rng.int_range(0, len(rock_colors) - 1)]
        rr = rng.range(0.16, 0.28)
        vm.cyl_grounded(rc, r_bot=rr * 0.55, r_top=rr * 0.92, height=rr * 1.15, segs=5, ox=rock_x, oy=rock_y, oz=rock_z)
    group.add(vines_group)

    # 将主岛底座全部真实三角面注册供 WaterSystem 做水平射线贴壁投射
    reset_island_triangles()
    for bk in group.mesh.buckets.values():
        pos = bk.positions
        idx_list = bk.indices
        for k in range(0, len(idx_list), 3):
            ia, ib, ic = idx_list[k] * 3, idx_list[k + 1] * 3, idx_list[k + 2] * 3
            register_island_triangle(
                (pos[ia], pos[ia + 1], pos[ia + 2]),
                (pos[ib], pos[ib + 1], pos[ib + 2]),
                (pos[ic], pos[ic + 1], pos[ic + 2]),
            )

    # 在完成全部顶点扰动后，导出真实的溪流出口锚点 waterOutlet：
    # 取距出口最近的 grass_lip_out 多边形边的「真实垂直外法线」，确保瀑布左右两侧到浮岛边缘完全对称贴齐！
    if stream_path is not None:
        sx, sz = sample_stream_point(stream_path, 1.0)
        best_dist2 = 1e9
        best_proj = (sx, 0.0, sz)
        best_n = (0.0, 1.0)
        for i in range(segs):
            j = (i + 1) % segs
            ax, ay, az = grass_lip_out[i]
            bx, by, bz = grass_lip_out[j]
            dx, dz = bx - ax, bz - az
            seg_len2 = dx * dx + dz * dz
            if seg_len2 < 1e-8:
                continue
            u = min(1.0, max(0.0, ((sx - ax) * dx + (sz - az) * dz) / seg_len2))
            px = ax + u * dx
            py = ay + u * (by - ay)
            pz = az + u * dz
            d2 = (sx - px) ** 2 + (sz - pz) ** 2
            if d2 < best_dist2:
                best_dist2 = d2
                best_proj = (px, py, pz)
                # 边垂直法线，并强制朝岛外（与从原点指向边中点的向量同向）
                seg_l = math.sqrt(seg_len2)
                nx, nz = -dz / seg_l, dx / seg_l
                if nx * px + nz * pz < 0.0:
                    nx, nz = -nx, -nz
                best_n = (nx, nz)
        set_water_outlet(WaterOutlet(
            x=best_proj[0],
            y=min(best_proj[1], -0.10),
            z=best_proj[2],
            nx=best_n[0],
            nz=best_n[1],
            width=1.04,
        ))

    return group
