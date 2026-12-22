"""
地形高度查询契约（支持不平整山地 / 缓坡地表）。

提供两层查询：
1. sample_ground_y(x, z)：连续解析山地函数，供 IslandBase 生成顶点；
2. sample_mesh_ground_y(x, z)：对 IslandBase 实际生成的低模三角面做精确重心插值，
   供树木 / 建筑 / 道具摆放使用，彻底杜绝「低模弦切面低于解析曲面导致物体悬空」。
"""
from dataclasses import dataclass
import math


@dataclass(frozen=True)
class WaterOutlet:
    """主岛底座在完成全部顶点随机扰动后导出的真实溪流出口锚点。"""

    x: float
    y: float
    z: float
    nx: float
    nz: float
    width: float


_WATER_OUTLET: WaterOutlet | None = None


def set_water_outlet(outlet: WaterOutlet) -> None:
    global _WATER_OUTLET
    _WATER_OUTLET = outlet


def get_water_outlet() -> WaterOutlet | None:
    return _WATER_OUTLET

_TERRAIN_TRIS: list[tuple[tuple[float, float, float], tuple[float, float, float], tuple[float, float, float]]] = []
_ISLAND_TRIS: list[tuple[tuple[float, float, float], tuple[float, float, float], tuple[float, float, float]]] = []


def reset_island_triangles() -> None:
    _ISLAND_TRIS.clear()


def register_island_triangle(
    a: tuple[float, float, float],
    b: tuple[float, float, float],
    c: tuple[float, float, float],
) -> None:
    _ISLAND_TRIS.append((a, b, c))


def raycast_cliff_offset(
    ox: float,
    oz: float,
    dir_x: float,
    dir_z: float,
    y: float,
    far_dist: float = 6.0,
) -> float | None:
    """
    Möller–Trumbore 水平射线投射：
    从岛外 (ox + dir * far_dist, y, oz + dir * far_dist) 沿 -dir 朝岛内发射水平射线，
    返回相对 (ox, oz) 的最外侧交点偏移 s（正值=在外侧，负值=在内侧）。
    若该高度低于岩底未击中任何三角面，则返回 None。
    """
    ro_x = ox + dir_x * far_dist
    ro_y = y
    ro_z = oz + dir_z * far_dist
    rd_x, rd_y, rd_z = -dir_x, 0.0, -dir_z

    eps = 1e-6
    best_t: float | None = None
    for a, b, c in _ISLAND_TRIS:
        # 快速 Y 包围盒剔除
        min_y = min(a[1], b[1], c[1])
        max_y = max(a[1], b[1], c[1])
        if y < min_y - eps or y > max_y + eps:
            continue

        e1x, e1y, e1z = b[0] - a[0], b[1] - a[1], b[2] - a[2]
        e2x, e2y, e2z = c[0] - a[0], c[1] - a[1], c[2] - a[2]
        px = rd_y * e2z - rd_z * e2y
        py = rd_z * e2x - rd_x * e2z
        pz = rd_x * e2y - rd_y * e2x
        det = e1x * px + e1y * py + e1z * pz
        if abs(det) < eps:
            continue
        inv_det = 1.0 / det
        tx, ty, tz = ro_x - a[0], ro_y - a[1], ro_z - a[2]
        u = (tx * px + ty * py + tz * pz) * inv_det
        if u < -eps or u > 1.0 + eps:
            continue
        qx = ty * e1z - tz * e1y
        qy = tz * e1x - tx * e1z
        qz = tx * e1y - ty * e1x
        v = (rd_x * qx + rd_y * qy + rd_z * qz) * inv_det
        if v < -eps or u + v > 1.0 + eps:
            continue
        t = (e2x * qx + e2y * qy + e2z * qz) * inv_det
        if t >= 0.0 and (best_t is None or t < best_t):
            best_t = t

    if best_t is None:
        return None
    return far_dist - best_t

# 默认 S 形浅溪中心路径（XZ 控制点）：从西侧山脚蜿蜒绕过民居与风车之间，直抵前左悬崖出口。
DEFAULT_STREAM_PATH: tuple[tuple[float, float], ...] = (
    (-2.15, -1.25),
    (-1.90, -0.15),
    (-2.22, 1.05),
    (-1.85, 2.35),
    (-2.05, 3.85),
)


def sample_stream_point(path: tuple[tuple[float, float], ...], t: float) -> tuple[float, float]:
    """按归一化参数 t ∈ [0, 1] 沿 streamPath 分段线性插值返回 (x, z)。"""
    t = min(1.0, max(0.0, t))
    n = len(path) - 1
    if n <= 0:
        return path[0]
    scaled = t * n
    idx = min(int(scaled), n - 1)
    local_t = scaled - idx
    ax, az = path[idx]
    bx, bz = path[idx + 1]
    return (ax + (bx - ax) * local_t, az + (bz - az) * local_t)


def sample_stream_tangent(path: tuple[tuple[float, float], ...], t: float) -> tuple[float, float]:
    """返回归一化切线方向 (tx, tz)。"""
    a = sample_stream_point(path, max(0.0, t - 0.02))
    b = sample_stream_point(path, min(1.0, t + 0.02))
    dx, dz = b[0] - a[0], b[1] - a[1]
    ln = math.sqrt(dx * dx + dz * dz) or 1.0
    return (dx / ln, dz / ln)


def stream_distance_xz(x: float, z: float, path: tuple[tuple[float, float], ...] = DEFAULT_STREAM_PATH) -> float:
    """计算点 (x, z) 到 streamPath 折线的最短水平距离。"""
    best_d2 = 1e9
    for i in range(len(path) - 1):
        ax, az = path[i]
        bx, bz = path[i + 1]
        dx, dz = bx - ax, bz - az
        seg_len2 = dx * dx + dz * dz
        if seg_len2 < 1e-8:
            d2 = (x - ax) ** 2 + (z - az) ** 2
        else:
            u = min(1.0, max(0.0, ((x - ax) * dx + (z - az) * dz) / seg_len2))
            px, pz = ax + u * dx, az + u * dz
            d2 = (x - px) ** 2 + (z - pz) ** 2
        if d2 < best_d2:
            best_d2 = d2
    return math.sqrt(best_d2)


def stream_channel_depression(
    x: float,
    z: float,
    path: tuple[tuple[float, float], ...] = DEFAULT_STREAM_PATH,
    half_width: float = 0.68,
    depth: float = 0.14,
) -> float:
    """返回浅溪河床在 (x, z) 处的下凹深度（>= 0），边缘平滑过渡回草皮。"""
    d = stream_distance_xz(x, z, path)
    if d >= half_width:
        return 0.0
    t = (half_width - d) / half_width
    return depth * (t * t * (3.0 - 2.0 * t))


def _gaussian_mound(x: float, z: float, cx: float, cz: float, rx: float, rz: float, height: float) -> float:
    dx = (x - cx) / rx
    dz = (z - cz) / rz
    d2 = dx * dx + dz * dz
    if d2 > 6.0:
        return 0.0
    return height * math.exp(-d2)


def sample_ground_y(x: float, z: float) -> float:
    """
    返回主岛世界坐标 (x, z) 处的连续解析地表高度 y：
    - 后方偏左隆起一座主山丘（顶峰略抬高并在 1.52 处平顶成小平台，稳稳托住山顶重檐亭）；
    - 后方偏右带一座次山肩（约 0.95）；
    - 前中建筑区与外圈草皮包边平滑回归 Y = 0.0。
    """
    main_hill = _gaussian_mound(x, z, cx=-1.25, cz=-2.05, rx=2.05, rz=1.55, height=2.05)
    side_hill = _gaussian_mound(x, z, cx=1.55, cz=-2.55, rx=1.65, rz=1.35, height=0.95)
    # 山顶温柔削平成小台地，避免亭子四角悬空
    main_plateau = min(main_hill, 1.52)
    raw = max(main_plateau, side_hill)

    r = math.sqrt((x / 1.04) ** 2 + (z / 0.94) ** 2)
    if r >= 4.15:
        edge_mask = 0.0
    elif r <= 3.05:
        edge_mask = 1.0
    else:
        t = (4.15 - r) / (4.15 - 3.05)
        edge_mask = t * t * (3.0 - 2.0 * t)

    if z >= 0.15:
        front_mask = 0.0
    elif z <= -1.25:
        front_mask = 1.0
    else:
        t = (-z + 0.15) / (1.25 + 0.15)
        front_mask = t * t * (3.0 - 2.0 * t)

    return raw * edge_mask * front_mask


def reset_terrain_triangles() -> None:
    _TERRAIN_TRIS.clear()


def register_terrain_triangle(
    a: tuple[float, float, float],
    b: tuple[float, float, float],
    c: tuple[float, float, float],
) -> None:
    _TERRAIN_TRIS.append((a, b, c))


def sample_mesh_ground_y(x: float, z: float, sink: float = 0.0) -> float:
    """
    在 IslandBase 实际生成的低模顶面三角网里做 XZ 投影重心插值，返回真实贴地高度。
    sink > 0 可让树干 / 岩石底缘微微嵌入斜坡，避免坡面边缘透缝。
    """
    eps = -1e-4
    for a, b, c in _TERRAIN_TRIS:
        ax, ay, az = a
        bx, by, bz = b
        cx, cy, cz = c
        denom = (bz - cz) * (ax - cx) + (cx - bx) * (az - cz)
        if abs(denom) < 1e-9:
            continue
        w1 = ((bz - cz) * (x - cx) + (cx - bx) * (z - cz)) / denom
        w2 = ((cz - az) * (x - cx) + (ax - cx) * (z - cz)) / denom
        w3 = 1.0 - w1 - w2
        if w1 >= eps and w2 >= eps and w3 >= eps:
            return w1 * ay + w2 * by + w3 * cy - sink
    return sample_ground_y(x, z) - sink
