"""
水系独立模块（WaterSystem）—— 封闭低模体积厚体 + 连续 Catmull-Rom 跌水弧重构版。

只修改本模块（不动主岛底座与建筑），满足全部 5 项重构契约：
1. 消除跳水板断层：沿同一条平滑 Catmull-Rom 曲线从崖口前自然下弯，形成饱满圆润的跌水弧（crest），平滑过渡到垂直微抛段。
2. 低模体积厚度：以矩形截面沿曲线扫掠封闭 3D 水体（翻越处略厚 ~0.11，下落末端自然收薄 ~0.025），侧面立体利落告别纸片感。
3. 统一单网格 + 连续 Alpha 渐变：嵌入 GLB 的纵向平滑 Alpha 渐变 PNG 贴图（单面 FrontSide 渲染，零前后叠影，缩短底部尾巴）。
4. 消除外弧毛刺与斜纹：运行时在 IslandScreen.kt 统一关闭 castShadows/receiveShadows；7 条实色乳白水纹沿外法线略微偏移防 Z-fighting。
5. 水沫贴合转折线 & 驳岸收口：10 颗小扁平乳白多面体紧贴下弯翻越顶沿簇拥；两侧石驳岸上沿略高于水平段水面。
"""
import math

from palette import MaterialColor, register_palette_variants
from rng import SeededRng
from scene_core import MeshBuilder, NodeGroup
from terrain import (
    DEFAULT_STREAM_PATH,
    get_water_outlet,
    raycast_cliff_offset,
    sample_mesh_ground_y,
    sample_stream_point,
    sample_stream_tangent,
)


def _catmull_rom(p0, p1, p2, p3, t: float) -> tuple[float, float, float]:
    t2 = t * t
    t3 = t2 * t
    return (
        0.5 * ((2.0 * p1[0]) + (-p0[0] + p2[0]) * t + (2.0 * p0[0] - 5.0 * p1[0] + 4.0 * p2[0] - p3[0]) * t2 + (-p0[0] + 3.0 * p1[0] - 3.0 * p2[0] + p3[0]) * t3),
        0.5 * ((2.0 * p1[1]) + (-p0[1] + p2[1]) * t + (2.0 * p0[1] - 5.0 * p1[1] + 4.0 * p2[1] - p3[1]) * t2 + (-p0[1] + 3.0 * p1[1] - 3.0 * p2[1] + p3[1]) * t3),
        0.5 * ((2.0 * p1[2]) + (-p0[2] + p2[2]) * t + (2.0 * p0[2] - 5.0 * p1[2] + 4.0 * p2[2] - p3[2]) * t2 + (-p0[2] + 3.0 * p1[2] - 3.0 * p2[2] + p3[2]) * t3),
    )


def _sample_catmull_chain(pts: list[tuple[float, float, float]], total_samples: int) -> list[tuple[float, float, float]]:
    if len(pts) < 2:
        return pts
    ext = [pts[0]] + pts + [pts[-1]]
    segs = len(pts) - 1
    out: list[tuple[float, float, float]] = []
    for i in range(total_samples + 1):
        u = (i / total_samples) * segs
        idx = min(int(u), segs - 1)
        out.append(_catmull_rom(ext[idx], ext[idx + 1], ext[idx + 2], ext[idx + 3], u - idx))
    return out


def _add_flat_foam_puff(
    mesh: MeshBuilder,
    rng: SeededRng,
    color: MaterialColor,
    cx: float,
    cy: float,
    cz: float,
    rx: float,
    ry: float,
    rz: float,
) -> None:
    """小而扁平的乳白色低模翻涌水花团。"""
    segs = 6
    phase = rng.range(0.0, math.tau)
    mid = [
        (
            cx + math.cos((i / segs) * math.tau + phase) * rx * rng.range(0.82, 1.18),
            cy + rng.range(-ry * 0.16, ry * 0.16),
            cz + math.sin((i / segs) * math.tau + phase) * rz * rng.range(0.82, 1.18),
        )
        for i in range(segs)
    ]
    top = (cx, cy + ry * 0.72, cz)
    bot = (cx, cy - ry * 0.42, cz)
    for i in range(segs):
        j = (i + 1) % segs
        mesh.tri(color, top, mid[j], mid[i])
        mesh.tri(color, bot, mid[i], mid[j])


def _add_faceted_boulder(
    mesh: MeshBuilder,
    rng: SeededRng,
    color: MaterialColor,
    cx: float,
    cy: float,
    cz: float,
    rx: float,
    ry: float,
    rz: float,
) -> None:
    """
    饱满、多切面的低模圆润块石（3 圈棱环 + 圆润微拱顶面，彻底告别扁平小帐篷尖锥）。
    默认几何中心位于 cy，调用方将 cy 下移即可深埋 40%~50% 进土里。
    """
    segs = rng.int_range(7, 8)
    phase = rng.range(0.0, math.tau)
    bot_ring, mid_ring, top_ring = [], [], []
    for i in range(segs):
        a = (i / segs) * math.tau + phase
        jr = rng.range(0.86, 1.14)
        ca, sa = math.cos(a), math.sin(a)
        bot_ring.append((cx + ca * rx * 0.88 * jr, cy - ry * 0.65, cz + sa * rz * 0.88 * jr))
        mid_ring.append((cx + ca * rx * 1.04 * jr, cy + rng.range(-ry * 0.08, ry * 0.14), cz + sa * rz * 1.04 * jr))
        top_ring.append((cx + ca * rx * 0.62 * jr, cy + ry * 0.72 + rng.range(-ry * 0.06, ry * 0.08), cz + sa * rz * 0.62 * jr))
    top_cap = (cx + rng.range(-rx * 0.10, rx * 0.10), cy + ry * 0.90, cz + rng.range(-rz * 0.10, rz * 0.10))
    bot_cap = (cx, cy - ry * 0.75, cz)
    for i in range(segs):
        j = (i + 1) % segs
        mesh.quad(color, bot_ring[i], mid_ring[i], mid_ring[j], bot_ring[j])
        mesh.quad(color, mid_ring[i], top_ring[i], top_ring[j], mid_ring[j])
        mesh.tri(color, top_cap, top_ring[j], top_ring[i])
        mesh.tri(color, bot_cap, bot_ring[i], bot_ring[j])


def create_water_system(
    rng: SeededRng,
    palette: dict[str, MaterialColor],
    stream_path: tuple[tuple[float, float], ...] = DEFAULT_STREAM_PATH,
) -> NodeGroup:
    """返回独立 WaterSystem 容器。"""
    water_mat = palette["water_continuous"]
    streak_mat = palette["water_streak_solid"]
    foam_mat = palette["water_foam"]
    bank_mat = palette["chuanxi_stone"]

    root = NodeGroup(name="WaterSystem")

    # 1. 构建平滑 3D 控制点（在岛内略沉在草坡中，靠近崖口平稳过渡越过草皮外缘，零草皮穿插线）
    ctrl_pts: list[tuple[float, float, float]] = []
    horiz_samples = 8
    for i in range(horiz_samples):
        t = (i / horiz_samples) * 0.94
        x, z = sample_stream_point(stream_path, t)
        gy = sample_mesh_ground_y(x, z)
        # 靠近崖口平滑抬至略高于草皮豁口底（+0.015），彻底消除草皮边弦穿插水面的横线
        lip_blend = max(0.0, (t - 0.68) / 0.26)
        base_y = max(-0.08, min(-0.012, gy + 0.014))
        y = base_y + lip_blend * 0.028
        ctrl_pts.append((x, y, z))

    outlet = get_water_outlet()
    if outlet is not None:
        ex, ez = outlet.x, outlet.z
        etx, etz = outlet.nx, outlet.nz
        lip_y = min(ctrl_pts[-1][1], -0.02)
    else:
        ex, ez = sample_stream_point(stream_path, 1.0)
        etx, etz = sample_stream_tangent(stream_path, 1.0)
        lip_y = ctrl_pts[-1][1]

    # 直接以 IslandBase 导出的真实出口锚点为基准，沿外法线略微向外推出 0.065，
    # 确保水体下落干净利落贴在绿边外侧，不再斜穿进绿草皮侧壁！
    drop_s = 0.065
    lip_ctrl = (ex + etx * drop_s, lip_y - 0.10, ez + etz * drop_s)

    ctrl_pts.extend([
        (ex + etx * (drop_s - 0.10), lip_y - 0.01, ez + etz * (drop_s - 0.10)),
        lip_ctrl,
        (ex + etx * (drop_s + 0.05), lip_y - 0.34, ez + etz * (drop_s + 0.05)),
        (ex + etx * (drop_s + 0.06), lip_y - 0.85, ez + etz * (drop_s + 0.06)),
        (ex + etx * (drop_s + 0.06), lip_y - 1.55, ez + etz * (drop_s + 0.06)),
        (ex + etx * (drop_s + 0.06), lip_y - 2.30, ez + etz * (drop_s + 0.06)),
        (ex + etx * (drop_s + 0.06), lip_y - 2.95, ez + etz * (drop_s + 0.06)),
    ])

    total_samples = 48
    spine = _sample_catmull_chain(ctrl_pts, total_samples)
    arc = [0.0]
    for i in range(1, len(spine)):
        dx = spine[i][0] - spine[i - 1][0]
        dy = spine[i][1] - spine[i - 1][1]
        dz = spine[i][2] - spine[i - 1][2]
        arc.append(arc[-1] + math.sqrt(dx * dx + dy * dy + dz * dz))
    total_arc = arc[-1] or 1.0

    lip_i = min(range(len(spine)), key=lambda i: (spine[i][0] - lip_ctrl[0]) ** 2 + (spine[i][2] - lip_ctrl[2]) ** 2)
    lip_arc_frac = arc[lip_i] / total_arc

    stream_half_w = 0.52
    side_vecs: list[tuple[float, float, float]] = []
    out_vecs: list[tuple[float, float, float]] = []
    widths: list[float] = []
    thicknesses: list[float] = []

    top_l: list[tuple[float, float, float]] = []
    top_r: list[tuple[float, float, float]] = []
    bot_l: list[tuple[float, float, float]] = []
    bot_r: list[tuple[float, float, float]] = []

    for i, (px, py, pz) in enumerate(spine):
        p_prev = spine[max(0, i - 1)]
        p_next = spine[min(len(spine) - 1, i + 1)]
        tx, ty, tz = p_next[0] - p_prev[0], p_next[1] - p_prev[1], p_next[2] - p_prev[2]
        tl = math.sqrt(tx * tx + ty * ty + tz * tz) or 1.0
        tx, ty, tz = tx / tl, ty / tl, tz / tl

        # 悬崖转折及垂直下落段强制使用固定的外崖基准横向向量，防止曲线略微内收时 sx/sz 翻转 180° 拧成蝴蝶结
        if i >= lip_i - 2:
            sx, sz = -etz, etx
        else:
            htl = math.sqrt(tx * tx + tz * tz)
            if htl > 1e-4:
                sx, sz = -tz / htl, tx / htl
            else:
                sx, sz = -etz, etx
        side_vecs.append((sx, 0.0, sz))

        # 外表面法线（朝上/朝外）
        nx = -sz * ty
        ny = sz * tx - sx * tz
        nz = sx * ty
        nl = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
        nx, ny, nz = nx / nl, ny / nl, nz / nl
        if ny < -0.15 and i <= lip_i:
            nx, ny, nz = -nx, -ny, -nz
        # 垂直段法线强制朝外（+etx/+etz）保证方向一致
        if i > lip_i and (nx * etx + nz * etz) < 0.0:
            nx, ny, nz = -nx, -ny, -nz
        out_vecs.append((nx, ny, nz))

        frac = arc[i] / total_arc
        if i <= lip_i:
            local_u = i / max(1, lip_i)
            w = stream_half_w * (0.80 + 0.22 * math.sin(local_u * math.pi))
            wobble = 0.0
            # 水平段仅保留极薄水体（0.025），沉在草皮面之下；仅接近崖口瀑布处略增厚至 0.09
            thick = 0.025 + 0.065 * (local_u ** 4)
        else:
            drop_t = (frac - lip_arc_frac) / max(1e-4, 1.0 - lip_arc_frac)
            w = stream_half_w * 0.80 * (1.0 - 0.34 * (drop_t ** 1.15))
            wobble = 0.026 * math.sin(drop_t * 12.0 + 0.5) * drop_t
            # 翻越处饱满 0.09，下落末端收薄至 0.022
            thick = 0.09 * (1.0 - 0.76 * (drop_t ** 1.1))

        widths.append(w)
        thicknesses.append(thick)
        half_t = thick * 0.5

        lx, lz = px + sx * (w + wobble), pz + sz * (w + wobble)
        rx, rz = px - sx * (w - wobble), pz - sz * (w - wobble)

        top_l.append((lx + nx * half_t, py + ny * half_t, lz + nz * half_t))
        top_r.append((rx + nx * half_t, py + ny * half_t, rz + nz * half_t))
        bot_l.append((lx - nx * half_t, py - ny * half_t, lz - nz * half_t))
        bot_r.append((rx - nx * half_t, py - ny * half_t, rz - nz * half_t))

    # 2. 饱满多切面圆润块石驳岸（强制深埋 45% 进草皮/泥土，彻底告别小帐篷尖锥）
    stone_colors = register_palette_variants(palette, "chuanxi_stone", (-0.045, -0.015, 0.015, 0.045))
    stones_node = NodeGroup(name="stream_stones")
    stm_stones = stones_node.mesh
    stone_count = 15
    for side in (-1.0, 1.0):
        for k in range(stone_count):
            t_raw = 0.02 + (k / (stone_count - 1)) * 0.90
            # 石桥桥墩正下方留出通道
            if 0.49 <= t_raw <= 0.63:
                continue
            tj = max(0.01, min(0.95, t_raw + rng.range(-0.012, 0.012)))
            sx_p, sz_p = sample_stream_point(stream_path, tj)
            stx, stz = sample_stream_tangent(stream_path, tj)
            nx_p, nz_p = -stz, stx
            local_half_w = stream_half_w * (0.80 + 0.22 * math.sin(tj * math.pi))
            r = rng.range(0.14, 0.22)
            # 紧贴并微微吃进水缘，彻底包裹遮盖水草接缝
            dist = local_half_w + r * 0.22
            px = sx_p + side * nx_p * dist
            pz = sz_p + side * nz_p * dist
            py = sample_mesh_ground_y(px, pz)
            ry = r * rng.range(0.68, 0.92)
            # 向下深埋约 45%（几何中心几乎贴地或略低于地面）
            center_y = py + ry * 0.10
            col = stone_colors[rng.int_range(0, len(stone_colors) - 1)]
            _add_faceted_boulder(
                stm_stones, rng, col,
                cx=px, cy=center_y, cz=pz,
                rx=r * rng.range(0.98, 1.28),
                ry=ry,
                rz=r * rng.range(0.95, 1.25),
            )

    # 2b. 瀑布出口左右两侧各 2 块厚重压边巨石，平行悬崖边对称收紧并深埋，彻底封死左右接缝
    out_px, out_pz = -etz, etx
    for side in (-1.0, 1.0):
        # 主夹口巨石（略向岛内收紧并深埋，避免伸出形成灰石小檐口）
        r1 = rng.range(0.24, 0.28)
        ry1 = r1 * 0.84
        d1 = stream_half_w * 0.82 + r1 * 0.16
        _add_faceted_boulder(
            stm_stones, rng, stone_colors[0],
            cx=ex + side * out_px * d1 - etx * 0.06,
            cy=lip_y - 0.02,
            cz=ez + side * out_pz * d1 - etz * 0.06,
            rx=r1 * 1.12, ry=ry1, rz=r1 * 1.05,
        )
        # 内侧衔接块石
        r2 = rng.range(0.18, 0.22)
        ry2 = r2 * 0.78
        d2 = stream_half_w * 0.84 + r2 * 0.26
        _add_faceted_boulder(
            stm_stones, rng, stone_colors[2],
            cx=ex + side * out_px * d2 - etx * 0.34,
            cy=lip_y + ry2 * 0.05,
            cz=ez + side * out_pz * d2 - etz * 0.34,
            rx=r2 * 1.08, ry=ry2, rz=r2 * 1.04,
        )
    root.add(stones_node)

    # 3. 封闭低模体积水体（单一连续网格，外表面 FrontSide + 平滑纵向 Alpha 渐变贴图）
    water_node = NodeGroup(name="water_continuous")
    wm = water_node.mesh
    for i in range(total_samples):
        v0 = arc[i] / total_arc
        v1 = arc[i + 1] / total_arc
        # 外表面（顶面 / 瀑布正面）
        wm.tri_uv(water_mat, top_l[i], top_l[i + 1], top_r[i], (0.0, v0), (0.0, v1), (1.0, v0))
        wm.tri_uv(water_mat, top_r[i], top_l[i + 1], top_r[i + 1], (1.0, v0), (0.0, v1), (1.0, v1))
        # 底面 / 瀑布背面
        wm.tri_uv(water_mat, bot_r[i], bot_l[i + 1], bot_l[i], (1.0, v0), (0.0, v1), (0.0, v0))
        wm.tri_uv(water_mat, bot_r[i + 1], bot_l[i + 1], bot_r[i], (1.0, v1), (0.0, v1), (1.0, v0))
        # 左侧厚度封闭面
        wm.tri_uv(water_mat, bot_l[i], bot_l[i + 1], top_l[i], (0.0, v0), (0.0, v1), (0.2, v0))
        wm.tri_uv(water_mat, top_l[i], bot_l[i + 1], top_l[i + 1], (0.2, v0), (0.0, v1), (0.2, v1))
        # 右侧厚度封闭面
        wm.tri_uv(water_mat, top_r[i], top_r[i + 1], bot_r[i], (0.8, v0), (0.8, v1), (1.0, v0))
        wm.tri_uv(water_mat, bot_r[i], top_r[i + 1], bot_r[i + 1], (1.0, v0), (0.8, v1), (1.0, v1))
    # 源头端封口
    wm.tri_uv(water_mat, bot_l[0], top_l[0], top_r[0], (0.0, 0.0), (0.0, 0.0), (1.0, 0.0))
    wm.tri_uv(water_mat, bot_l[0], top_r[0], bot_r[0], (0.0, 0.0), (1.0, 0.0), (1.0, 0.0))
    root.add(water_node)

    # 4. 7 条两端渐尖乳白流动水纹条带（严格沿外表面法线向外偏移 +0.022，消除 Z-fighting）
    streaks_node = NodeGroup(name="waterfall_streaks")
    stm = streaks_node.mesh
    streak_count = 7
    for s_idx in range(streak_count):
        u = -0.68 + (s_idx / (streak_count - 1)) * 1.36 + rng.range(-0.07, 0.07)
        start_i = min(total_samples - 8, lip_i + rng.int_range(0, 7))
        end_i = min(total_samples - 3, start_i + rng.int_range(6, 11))
        base_sw = rng.range(0.016, 0.028)
        off = 0.022
        seg_count = max(1, end_i - start_i)
        for k in range(seg_count):
            i0 = start_i + k
            i1 = i0 + 1
            e0 = math.sin((k / seg_count) * math.pi)
            e1 = math.sin(((k + 1) / seg_count) * math.pi)
            sw0 = max(0.002, base_sw * e0)
            sw1 = max(0.002, base_sw * e1)
            px0, py0, pz0 = spine[i0]
            px1, py1, pz1 = spine[i1]
            sx0, _, sz0 = side_vecs[i0]
            sx1, _, sz1 = side_vecs[i1]
            nx0, ny0, nz0 = out_vecs[i0]
            nx1, ny1, nz1 = out_vecs[i1]
            ht0 = thicknesses[i0] * 0.5 + off
            ht1 = thicknesses[i1] * 0.5 + off
            cx0 = px0 + sx0 * (widths[i0] * u) + nx0 * ht0
            cy0 = py0 + ny0 * ht0
            cz0 = pz0 + sz0 * (widths[i0] * u) + nz0 * ht0
            cx1 = px1 + sx1 * (widths[i1] * u) + nx1 * ht1
            cy1 = py1 + ny1 * ht1
            cz1 = pz1 + sz1 * (widths[i1] * u) + nz1 * ht1
            p0 = (cx0 - sx0 * sw0, cy0, cz0 - sz0 * sw0)
            p1 = (cx0 + sx0 * sw0, cy0, cz0 + sz0 * sw0)
            p2 = (cx1 + sx1 * sw1, cy1, cz1 + sz1 * sw1)
            p3 = (cx1 - sx1 * sw1, cy1, cz1 - sz1 * sw1)
            stm.quad(streak_mat, p0, p3, p2, p1)
    root.add(streaks_node)

    # 5. 水沫（foam）：紧贴 waterOutlet 翻越弧顶线聚拢，略微压入水面避免飘在石头外侧空中
    foam_node = NodeGroup(name="foam")
    fm = foam_node.mesh
    foam_count = 10
    for f_idx in range(foam_count):
        u = -0.62 + (f_idx / (foam_count - 1)) * 1.24 + rng.range(-0.06, 0.06)
        sample_i = max(0, min(total_samples - 1, lip_i + rng.int_range(-1, 1)))
        px, py, pz = spine[sample_i]
        sx, _, sz = side_vecs[sample_i]
        nx, ny, nz = out_vecs[sample_i]
        ht = thicknesses[sample_i] * 0.5
        r = rng.range(0.036, 0.072)
        _add_flat_foam_puff(
            fm, rng, foam_mat,
            cx=px + sx * (widths[sample_i] * u) + nx * (ht - 0.012),
            cy=py + ny * (ht - 0.012),
            cz=pz + sz * (widths[sample_i] * u) + nz * (ht - 0.012),
            rx=r * rng.range(0.95, 1.28),
            ry=r * rng.range(0.42, 0.62),
            rz=r * rng.range(0.90, 1.22),
        )
    root.add(foam_node)

    return root
