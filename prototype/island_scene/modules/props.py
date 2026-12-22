"""
川西风小道具模块（Props：不规则青石板踏脚石 / 低矮竹篱笆段 / 银杏落叶斑块）。

契约：
- 每个工厂函数遵守局部原点 (0, 0, 0) 严格位于物体底部中心（enforce_bottom_origin=True）。
- 接收 scale / seed / color_variant 参数。
"""
import math

from palette import MaterialColor, register_palette_variants
from rng import SeededRng
from scene_core import NodeGroup
from terrain import sample_mesh_ground_y


def create_stepping_stone(
    name: str,
    palette: dict[str, MaterialColor],
    scale: float = 1.0,
    seed: int = 301,
    color_variant: int = 0,
) -> NodeGroup:
    """不规则多边形青石板踏脚石。"""
    rng = SeededRng(seed)
    stones = register_palette_variants(palette, "chuanxi_stone", (-0.03, 0.0, 0.035))
    col = stones[color_variant % len(stones)]

    node = NodeGroup(name=name, enforce_bottom_origin=True, scale=(scale, scale, scale))
    segs = rng.int_range(5, 7)
    phase = rng.range(0.0, math.tau)
    ex, ez = rng.range(0.85, 1.35), rng.range(0.75, 1.20)
    r = rng.range(0.20, 0.28)
    h = rng.range(0.045, 0.075)

    bot_pts, top_pts = [], []
    for i in range(segs):
        a = (i / segs) * math.tau + phase
        jr = r * (1.0 + rng.range(-0.22, 0.22))
        x, z = math.cos(a) * jr * ex, math.sin(a) * jr * ez
        bot_pts.append((x * 1.06, 0.0, z * 1.06))
        top_pts.append((x * 0.94, h, z * 0.94))

    for i in range(segs):
        j = (i + 1) % segs
        node.mesh.quad(col, bot_pts[i], top_pts[i], top_pts[j], bot_pts[j])
        node.mesh.tri(col, (0.0, h, 0.0), top_pts[j], top_pts[i])
        node.mesh.tri(col, (0.0, 0.0, 0.0), bot_pts[i], bot_pts[j])
    return node


def create_bamboo_fence(
    name: str,
    palette: dict[str, MaterialColor],
    scale: float = 1.0,
    seed: int = 302,
    color_variant: int = 0,
) -> NodeGroup:
    """低矮竹篱笆段（4 根细竹立柱 + 2 根横绑竹竿 + 绳结）。"""
    _ = color_variant
    rng = SeededRng(seed)
    bamboo = palette["bamboo_pole"]
    tie = palette["bamboo_tie"]

    node = NodeGroup(name=name, enforce_bottom_origin=True, scale=(scale, scale, scale))
    m = node.mesh
    width = rng.range(0.88, 1.06)
    posts = 4
    for i in range(posts):
        px = -width * 0.5 + (i / (posts - 1)) * width
        ph = rng.range(0.32, 0.40)
        m.cyl_grounded(bamboo, r_bot=0.026, r_top=0.022, height=ph, segs=5, ox=px, oy=0.0, oz=rng.range(-0.015, 0.015))
        # 绑绳小环
        for hy in (0.14, 0.27):
            m.box_centered(tie, 0.06, 0.028, 0.06, cx=px, cy=hy, cz=0.0)
    # 两条横向竹竿
    for hy in (0.14, 0.27):
        m.box_centered(bamboo, width + 0.14, 0.032, 0.032, cx=0.0, cy=hy, cz=0.024)
    return node


def create_ginkgo_leaf_patch(
    name: str,
    palette: dict[str, MaterialColor],
    scale: float = 1.0,
    seed: int = 303,
    color_variant: int = 0,
) -> NodeGroup:
    """银杏落叶斑块：贴地极薄的金黄色低模碎多边形（铺在银杏树下营造秋日氛围）。"""
    rng = SeededRng(seed)
    golds = [palette["ginkgo_gold"], palette["ginkgo_bright"], palette["ginkgo_amber"]]
    node = NodeGroup(name=name, enforce_bottom_origin=True, scale=(scale, scale, scale))
    m = node.mesh

    count = rng.int_range(5, 7)
    for idx in range(count):
        col = golds[(idx + color_variant) % len(golds)]
        cx = rng.range(-0.42, 0.42)
        cz = rng.range(-0.42, 0.42)
        y = 0.008 + idx * 0.002
        r = rng.range(0.08, 0.15)
        a0 = rng.range(0.0, math.tau)
        p1 = (cx + math.cos(a0) * r, y, cz + math.sin(a0) * r)
        p2 = (cx + math.cos(a0 + 2.1) * r * 0.85, y, cz + math.sin(a0 + 2.1) * r * 0.85)
        p3 = (cx + math.cos(a0 + 4.2) * r * 0.92, y, cz + math.sin(a0 + 4.2) * r * 0.92)
        m.tri(col, p1, p3, p2)
    # 保证局部 min_y == 0.0
    m.box_grounded(golds[0], 0.02, 0.004, 0.02, oy=0.0)
    return node


def create_stone_bridge(
    name: str,
    palette: dict[str, MaterialColor],
    scale: float = 1.0,
    seed: int = 304,
    color_variant: int = 0,
) -> NodeGroup:
    """横跨加宽浅溪的青石平板小石桥（跨距覆盖两岸石驳岸，桥面拱起高于水面，带低矮护栏石沿）。"""
    _ = (seed, color_variant)
    stones = register_palette_variants(palette, "chuanxi_stone", (-0.03, 0.0, 0.035))
    node = NodeGroup(name=name, enforce_bottom_origin=True, scale=(scale, scale, scale))
    m = node.mesh
    # 左右桥墩（跨距 ±0.66，稳稳落在两岸石驳岸上）
    m.box_grounded(stones[0], 0.28, 0.22, 0.58, ox=-0.66, oy=0.0)
    m.box_grounded(stones[0], 0.28, 0.22, 0.58, ox=0.66, oy=0.0)
    # 两侧引坡石踏板（平滑衔接岸面）
    m.box_grounded(stones[1], 0.28, 0.16, 0.50, ox=-0.90, oy=0.0)
    m.box_grounded(stones[1], 0.28, 0.16, 0.50, ox=0.90, oy=0.0)
    # 微拱青石平板桥面（明显高于水面，带厚重石材侧边）
    m.box_grounded(stones[2], 1.62, 0.09, 0.54, oy=0.20)
    m.box_grounded(stones[1], 1.12, 0.05, 0.50, oy=0.28)
    # 两侧低矮川西石沿护栏
    for sz in (-0.23, 0.23):
        m.box_grounded(stones[0], 1.48, 0.09, 0.055, oy=0.29, oz=sz)
        for px in (-0.66, 0.0, 0.66):
            m.box_grounded(stones[2], 0.09, 0.14, 0.09, ox=px, oy=0.29, oz=sz)
    return node


def create_grass_tuft(
    name: str,
    palette: dict[str, MaterialColor],
    scale: float = 1.0,
    seed: int = 305,
    color_variant: int = 0,
) -> NodeGroup:
    """低模小草丛：3~4 片微向外倾展的扁平三角形草叶，底部严格贴齐 y = 0。"""
    rng = SeededRng(seed)
    greens = [
        palette["crop_leaf_fresh"],
        palette["crop_leaf_dark"],
        palette["banyan_olive"],
    ]
    node = NodeGroup(name=name, enforce_bottom_origin=True, scale=(scale, scale, scale))
    m = node.mesh
    blades = rng.int_range(3, 4)
    base_ang = rng.range(0.0, math.tau)
    for i in range(blades):
        a = base_ang + (i / blades) * math.tau + rng.range(-0.35, 0.35)
        ca, sa = math.cos(a), math.sin(a)
        px, pz = -sa, ca
        col = greens[(i + color_variant) % len(greens)]
        w = rng.range(0.032, 0.048)
        h = rng.range(0.11, 0.19)
        lean = rng.range(0.05, 0.10)
        p0 = (px * w, 0.0, pz * w)
        p1 = (-px * w, 0.0, -pz * w)
        tip = (ca * lean, h, sa * lean)
        # 双面保证 360° 都清晰可见
        m.tri(col, p0, p1, tip)
        m.tri(col, p1, p0, tip)
    return node


def create_props_group(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    """返回独立 Props 容器：青石板踏脚石小径 + 低矮竹篱笆段 + 银杏树下金黄落叶斑块。"""
    group = NodeGroup(name="Props")

    # 1. 青石板踏脚石（从主屋石阶蜿蜒引向前侧农田）
    stepping_coords = [
        (0.20, 0.42, 0.95),
        (-0.08, 0.78, 0.85),
        (-0.32, 1.15, 0.92),
        (-0.18, 1.52, 0.80),
        (0.55, 0.88, 0.78),
        (1.05, 1.10, 0.88),
        (-1.05, 0.92, 0.86),
    ]
    for idx, (x, z, sc) in enumerate(stepping_coords):
        st = create_stepping_stone(f"SteppingStone_0{idx + 1}", palette, scale=sc, seed=rng.int_range(1000, 9999), color_variant=idx)
        st.translation = (x, sample_mesh_ground_y(x, z, sink=0.01), z)
        st.rotation_y = rng.range(0.0, math.tau)
        group.add(st)

    # 2. 低矮竹篱笆段（围合前侧双农田边缘）
    fence_coords = [
        (-1.05, 2.52, 0.05, 0.96),
        (0.28, 2.60, -0.14, 0.92),
        (-1.72, 1.98, 1.48, 0.86),
        (1.08, 1.66, 1.32, 0.84),
    ]
    for idx, (x, z, rot, sc) in enumerate(fence_coords):
        fe = create_bamboo_fence(f"BambooFence_0{idx + 1}", palette, scale=sc, seed=rng.int_range(1000, 9999), color_variant=idx)
        fe.translation = (x, sample_mesh_ground_y(x, z, sink=0.02), z)
        fe.rotation_y = rot
        group.add(fe)

    # 3. 银杏落叶斑块（东侧银杏林下铺密 + 院落石阶与竹篱笆边零星飘落）
    leaf_coords = [
        (2.15, 1.05, 1.15),
        (2.85, 0.45, 1.08),
        (2.45, 1.72, 1.02),
        (1.78, 1.98, 0.92),
        (3.25, -0.35, 0.96),
        (2.65, 1.18, 0.88),
        (1.42, 1.48, 0.78),
        (0.95, 1.15, 0.72),
        (1.85, 2.55, 0.76),
    ]
    for idx, (x, z, sc) in enumerate(leaf_coords):
        lf = create_ginkgo_leaf_patch(f"GinkgoLeaves_0{idx + 1}", palette, scale=sc, seed=rng.int_range(1000, 9999), color_variant=idx)
        lf.translation = (x, sample_mesh_ground_y(x, z, sink=0.0), z)
        lf.rotation_y = rng.range(0.0, math.tau)
        group.add(lf)

    # 4. 地面低模小草丛（自然点缀空旷草坪、山脚、风车旁与岛缘）
    grass_coords = [
        (3.45, 1.45, 1.05),
        (3.75, 0.82, 0.90),
        (3.15, 2.15, 1.00),
        (1.45, 2.75, 0.95),
        (0.55, 3.05, 1.10),
        (-0.35, 3.10, 0.92),
        (-3.35, 1.35, 1.05),
        (-3.75, 0.55, 0.95),
        (-3.45, -0.45, 0.88),
        (-2.25, 0.05, 0.82),
        (-1.45, 2.85, 0.90),
        (0.85, -1.65, 1.02),
        (2.45, -1.85, 0.92),
        (-2.75, -1.75, 0.96),
        (3.05, -1.35, 0.86),
        (-0.65, -3.15, 0.98),
        (1.15, -2.95, 0.92),
        (3.85, -0.15, 0.85),
    ]
    for idx, (x, z, sc) in enumerate(grass_coords):
        gt = create_grass_tuft(f"GrassTuft_{idx + 1:02d}", palette, scale=sc, seed=rng.int_range(1000, 9999), color_variant=idx)
        gt.translation = (x, sample_mesh_ground_y(x, z, sink=0.015), z)
        gt.rotation_y = rng.range(0.0, math.tau)
        group.add(gt)

    return group
