"""
云朵模块（Clouds）—— 柔顺蓬松的微冷白非对称云团与高空云丝。

契约：
- 独立使用平滑着色材质 `cloud_puff_smooth`（#f8fbff 微冷白 + 浅天蓝自发光 #dceeff），
  完全与地形/岩石 flatShading 硬切面材质解耦。
- 每朵云由 1 个饱满圆润主球（Y 轴 0.65~0.80）+ 3~5 个大小悬殊附属球在 X/Y/Z
  三维方向自然簇拥组成，彻底打破刀切平底与三连砖轮廓。
- 局部原点 (0, 0, 0) 仍满足底部边界契约（enforce_bottom_origin=True）。
- Filament 侧对所有 `Cloud_*` 节点关闭 castShadow / receiveShadow。
"""
import math

from palette import MaterialColor
from rng import SeededRng
from scene_core import NodeGroup


def create_cloud(
    name: str,
    palette: dict[str, MaterialColor],
    scale: float = 1.0,
    seed: int = 401,
    aspect_x: float = 1.0,
    aspect_y: float = 1.0,
    mirror_x: float = 1.0,
    wisp: bool = False,
) -> NodeGroup:
    rng = SeededRng(seed)
    cloud_mat = palette["cloud_puff_smooth"]
    node = NodeGroup(name=name, enforce_bottom_origin=True, scale=(scale, scale, scale))
    m = node.mesh

    puffs: list[tuple[float, float, float, float, float, float]] = []

    if wisp:
        # 纤细舒展的高空小云丝：拉长扁柔主团 + 2~3 个错落小尾团
        main_r = rng.range(0.42, 0.52)
        main_rx = main_r * rng.range(1.65, 2.05) * aspect_x
        main_ry = main_r * rng.range(0.40, 0.50) * aspect_y
        main_rz = main_r * rng.range(0.70, 0.88)
        puffs.append((0.0, 0.0, 0.0, main_rx, main_ry, main_rz))

        sat_count = rng.int_range(2, 3)
        for i in range(sat_count):
            side = (-1.0 if i % 2 == 0 else 1.0) * mirror_x
            sr = main_r * rng.range(0.42, 0.65)
            rx = sr * rng.range(1.45, 1.85) * aspect_x
            ry = sr * rng.range(0.36, 0.48) * aspect_y
            rz = sr * rng.range(0.65, 0.85)
            cx = side * (main_rx * rng.range(0.62, 0.98) + i * 0.18)
            cy = rng.range(-0.06, 0.10)
            cz = rng.range(-0.18, 0.18)
            puffs.append((cx, cy, cz, rx, ry, rz))
    else:
        # 非对称蓬松云团：1 个明显更大的饱满主球 + 3~5 个三维簇拥的附属小球
        main_r = rng.range(0.68, 0.82)
        main_rx = main_r * rng.range(1.06, 1.24) * aspect_x
        main_ry = main_r * rng.range(0.66, 0.78) * aspect_y
        main_rz = main_r * rng.range(0.90, 1.08)
        puffs.append((0.0, 0.0, 0.0, main_rx, main_ry, main_rz))

        sat_count = rng.int_range(3, 5)
        # 在水平方向错开角度，再叠加 Y/Z 景深起伏，避免共线排排坐
        base_angle = rng.range(0.0, math.tau)
        for i in range(sat_count):
            ratio = rng.range(0.38, 0.68)
            sr = main_r * ratio
            rx = sr * rng.range(0.96, 1.20) * aspect_x
            ry = sr * rng.range(0.66, 0.84) * aspect_y
            rz = sr * rng.range(0.86, 1.06)

            angle = base_angle + (i / sat_count) * math.tau + rng.range(-0.42, 0.42)
            # X 方向稍舒展、Z 方向保留前后景深厚度，拉开蓬松团块感
            dist_x = math.cos(angle) * (main_rx * rng.range(0.68, 1.08)) * mirror_x
            dist_z = math.sin(angle) * (main_rz * rng.range(0.38, 0.78))
            # Y 方向允许上下错落（底沿轻微起伏，非刀切水平线）
            dist_y = rng.range(-main_ry * 0.30, main_ry * 0.42)
            puffs.append((dist_x, dist_y, dist_z, rx, ry, rz))

    # 保持局部原点契约：整体上移使最低点恰好落在 y = 0.0
    min_y = min(cy - ry for _, cy, _, _, ry, _ in puffs)
    for cx, cy, cz, rx, ry, rz in puffs:
        m.smooth_ellipsoid(
            cloud_mat,
            cx,
            cy - min_y,
            cz,
            rx,
            ry,
            rz,
            rings=10,
            segs=14,
        )

    return node


def create_clouds_group(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    """
    返回独立 Clouds 容器（5 朵层次分明的柔顺蓬松云团）：
    - 均匀错落分布在水平循环带上（间距约 3.1，总宽 15.5），
      确保在任意时刻屏幕上至少同时可见 4 朵云；
    - 全部位于建筑上方与后景安全区域内，避免转动时穿模；
    - 运行时在 Filament 中按相机 yaw 反向锁定，不随岛屿转动，并整体朝固定左/右方向循环漂移。
    """
    group = NodeGroup(name="Clouds")
    specs = [
        # (x, y, z, scale, aspect_x, aspect_y, mirror_x, wisp)
        (-6.20, 4.10, -2.85, 0.88, 1.08, 0.96, 1.0, False),   # 云 1：左侧循环位
        (-3.10, 3.85, -2.40, 1.02, 1.12, 0.96, -1.0, False),  # 云 2：左中大团主云
        (0.00, 5.05, -3.45, 1.14, 1.06, 1.00, 1.0, False),    # 云 3：后中远景高主云
        (3.10, 4.45, -2.75, 0.86, 1.10, 0.94, -1.0, False),   # 云 4：右中偏高云
        (6.20, 3.95, -2.35, 0.78, 1.00, 0.98, 1.0, False),    # 云 5：右侧循环补位云
    ]
    for idx, (x, y, z, sc, ax, ay, mx, is_wisp) in enumerate(specs, start=1):
        cloud = create_cloud(
            f"Cloud_0{idx}",
            palette,
            scale=sc,
            seed=rng.int_range(1000, 9999),
            aspect_x=ax,
            aspect_y=ay,
            mirror_x=mx,
            wisp=is_wisp,
        )
        cloud.translation = (x, y, z)
        cloud.rotation_y = rng.range(-0.32, 0.32)
        group.add(cloud)
    return group
