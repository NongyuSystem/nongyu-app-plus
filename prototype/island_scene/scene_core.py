"""
模块化 glTF 2.0 场景核心容器与导出器（零第三方依赖）。

核心契约：
- 每个独立物体工厂返回独立的 NodeGroup（对应 Three.js Group / Blender Collection），
  绝不与 IslandBase 合并网格。
- 岛上物体的局部原点 (0, 0, 0) 必须严格位于物体底部中心（local min_y == 0.0）。
"""
from __future__ import annotations

import json
import math
import struct
import zlib
from dataclasses import dataclass, field
from pathlib import Path

from palette import MaterialColor


def _make_vertical_alpha_png(height: int, fade_start_v: float, fade_end_v: float, base_alpha: float) -> bytes:
    """用纯标准库生成 4×H 纵向平滑 Alpha 渐变 PNG（RGB 恒白，由 baseColorFactor 着色）。"""
    width = 4
    rows = bytearray()
    for y in range(height):
        v = y / max(1, height - 1)
        if v <= fade_start_v:
            a = base_alpha
        elif v >= fade_end_v:
            a = 0.0
        else:
            t = (fade_end_v - v) / max(1e-5, fade_end_v - fade_start_v)
            # 平滑 cubic ease-out 衰减，消除截断感
            a = base_alpha * (t * t * (3.0 - 2.0 * t))
        byte_a = max(0, min(255, int(round(a * 255.0))))
        rows.append(0)  # PNG filter type None
        rows.extend((255, 255, 255, byte_a) * width)

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(rows), level=9)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


@dataclass
class MeshBucket:
    positions: list[float] = field(default_factory=list)
    normals: list[float] = field(default_factory=list)
    uvs: list[float] = field(default_factory=list)
    indices: list[int] = field(default_factory=list)


class MeshBuilder:
    """单个 NodeGroup 内的局部网格构建器（所有坐标均为相对该节点原点的局部坐标）。"""

    def __init__(self):
        self.buckets: dict[str, MeshBucket] = {}

    def _bucket(self, color: MaterialColor) -> MeshBucket:
        if color.name not in self.buckets:
            self.buckets[color.name] = MeshBucket()
        return self.buckets[color.name]

    def tri(self, color: MaterialColor, a, b, c) -> None:
        ux, uy, uz = b[0] - a[0], b[1] - a[1], b[2] - a[2]
        vx, vy, vz = c[0] - a[0], c[1] - a[1], c[2] - a[2]
        nx = uy * vz - uz * vy
        ny = uz * vx - ux * vz
        nz = ux * vy - uy * vx
        ln = math.sqrt(nx * nx + ny * ny + nz * nz)
        if ln < 1e-8:
            return
        n = (nx / ln, ny / ln, nz / ln)
        bk = self._bucket(color)
        base = len(bk.positions) // 3
        for p in (a, b, c):
            bk.positions.extend((float(p[0]), float(p[1]), float(p[2])))
            bk.normals.extend(n)
        bk.indices.extend((base, base + 1, base + 2))

    def tri_uv(self, color: MaterialColor, a, b, c, uva, uvb, uvc) -> None:
        ux, uy, uz = b[0] - a[0], b[1] - a[1], b[2] - a[2]
        vx, vy, vz = c[0] - a[0], c[1] - a[1], c[2] - a[2]
        nx = uy * vz - uz * vy
        ny = uz * vx - ux * vz
        nz = ux * vy - uy * vx
        ln = math.sqrt(nx * nx + ny * ny + nz * nz)
        if ln < 1e-8:
            return
        n = (nx / ln, ny / ln, nz / ln)
        bk = self._bucket(color)
        base = len(bk.positions) // 3
        for p, uv in ((a, uva), (b, uvb), (c, uvc)):
            bk.positions.extend((float(p[0]), float(p[1]), float(p[2])))
            bk.normals.extend(n)
            bk.uvs.extend((float(uv[0]), float(uv[1])))
        bk.indices.extend((base, base + 1, base + 2))

    def quad(self, color: MaterialColor, a, b, c, d) -> None:
        self.tri(color, a, b, c)
        self.tri(color, a, c, d)

    def box_grounded(
        self,
        color: MaterialColor,
        sx: float,
        sy: float,
        sz: float,
        ox: float = 0.0,
        oy: float = 0.0,
        oz: float = 0.0,
    ) -> None:
        """底面中心位于 (ox, oy, oz) 的占位长方体（默认底部贴齐局部 y = 0）。"""
        hx, hz = sx * 0.5, sz * 0.5
        y0, y1 = oy, oy + sy
        p000 = (ox - hx, y0, oz - hz)
        p100 = (ox + hx, y0, oz - hz)
        p110 = (ox + hx, y1, oz - hz)
        p010 = (ox - hx, y1, oz - hz)
        p001 = (ox - hx, y0, oz + hz)
        p101 = (ox + hx, y0, oz + hz)
        p111 = (ox + hx, y1, oz + hz)
        p011 = (ox - hx, y1, oz + hz)
        self.quad(color, p001, p101, p111, p011)  # +Z
        self.quad(color, p100, p000, p010, p110)  # -Z
        self.quad(color, p101, p100, p110, p111)  # +X
        self.quad(color, p000, p001, p011, p010)  # -X
        self.quad(color, p011, p111, p110, p010)  # +Y
        self.quad(color, p000, p100, p101, p001)  # -Y

    def box_centered(
        self,
        color: MaterialColor,
        sx: float,
        sy: float,
        sz: float,
        cx: float = 0.0,
        cy: float = 0.0,
        cz: float = 0.0,
    ) -> None:
        """几何中心位于 (cx, cy, cz) 的长方体（适合底座向下延伸或悬浮云块）。"""
        self.box_grounded(color, sx, sy, sz, ox=cx, oy=cy - sy * 0.5, oz=cz)

    def cyl_grounded(
        self,
        color: MaterialColor,
        r_bot: float,
        r_top: float,
        height: float,
        segs: int = 8,
        ox: float = 0.0,
        oy: float = 0.0,
        oz: float = 0.0,
    ) -> None:
        """底面中心位于 (ox, oy, oz) 的棱柱/圆台/圆锥。"""
        y0, y1 = oy, oy + height
        bot_pts = []
        top_pts = []
        for i in range(segs):
            a = (i / segs) * math.tau
            ca, sa = math.cos(a), math.sin(a)
            bot_pts.append((ox + ca * r_bot, y0, oz + sa * r_bot))
            top_pts.append((ox + ca * r_top, y1, oz + sa * r_top))
        bc = (ox, y0, oz)
        tc = (ox, y1, oz)
        for i in range(segs):
            j = (i + 1) % segs
            if r_top > 1e-4 or r_bot > 1e-4:
                self.quad(color, bot_pts[i], top_pts[i], top_pts[j], bot_pts[j])
            if r_top > 1e-4:
                self.tri(color, tc, top_pts[j], top_pts[i])
            if r_bot > 1e-4:
                self.tri(color, bc, bot_pts[i], bot_pts[j])

    def smooth_ellipsoid(
        self,
        color: MaterialColor,
        cx: float,
        cy: float,
        cz: float,
        rx: float,
        ry: float,
        rz: float,
        rings: int = 10,
        segs: int = 14,
    ) -> None:
        """
        光滑着色椭球体（flatShading: false），使用解析外法线保证顶点间柔和明暗过渡。
        专用于柔顺云朵，消除低模硬棱角水泥感。
        """
        bk = self._bucket(color)
        base = len(bk.positions) // 3
        inv_rx2 = 1.0 / max(1e-8, rx * rx)
        inv_ry2 = 1.0 / max(1e-8, ry * ry)
        inv_rz2 = 1.0 / max(1e-8, rz * rz)

        for r in range(rings + 1):
            phi = (r / rings) * math.pi  # 0 (北极 +Y) -> pi (南极 -Y)
            sp = math.sin(phi)
            cp = math.cos(phi)
            for s in range(segs):
                theta = (s / segs) * math.tau
                ct = math.cos(theta)
                st = math.sin(theta)
                dx = rx * sp * ct
                dy = ry * cp
                dz = rz * sp * st
                nx, ny, nz = dx * inv_rx2, dy * inv_ry2, dz * inv_rz2
                ln = math.sqrt(nx * nx + ny * ny + nz * nz)
                if ln < 1e-8:
                    nx, ny, nz = 0.0, 1.0, 0.0
                else:
                    nx, ny, nz = nx / ln, ny / ln, nz / ln
                bk.positions.extend((float(cx + dx), float(cy + dy), float(cz + dz)))
                bk.normals.extend((float(nx), float(ny), float(nz)))

        for r in range(rings):
            row0 = base + r * segs
            row1 = base + (r + 1) * segs
            for s in range(segs):
                ns = (s + 1) % segs
                a = row0 + s
                b = row1 + s
                c = row1 + ns
                d = row0 + ns
                if r != 0:
                    bk.indices.extend((a, c, b))
                if r != rings - 1:
                    bk.indices.extend((a, d, c))

    def local_bounds_y(self) -> tuple[float, float] | None:
        ys: list[float] = []
        for bk in self.buckets.values():
            ys.extend(bk.positions[1::3])
        if not ys:
            return None
        return (min(ys), max(ys))


@dataclass
class NodeGroup:
    """
    独立层级容器（对应 Three.js Group / Blender Collection）。
    导出为独立的 glTF Node，不与父级或其他物体合并网格。
    """

    name: str
    translation: tuple[float, float, float] = (0.0, 0.0, 0.0)
    rotation_y: float = 0.0
    rotation_x: float = 0.0
    rotation_z: float = 0.0
    scale: tuple[float, float, float] = (1.0, 1.0, 1.0)
    mesh: MeshBuilder = field(default_factory=MeshBuilder)
    children: list["NodeGroup"] = field(default_factory=list)
    enforce_bottom_origin: bool = False

    def add(self, child: "NodeGroup") -> "NodeGroup":
        self.children.append(child)
        return child

    def validate_origins(self, eps: float = 1e-4) -> None:
        """强制检查局部原点契约：标记 enforce_bottom_origin 的物体 min_y 必须等于 0。"""
        if self.enforce_bottom_origin:
            bounds = self.mesh.local_bounds_y()
            if bounds is not None:
                min_y, _ = bounds
                if abs(min_y) > eps:
                    raise AssertionError(
                        f"NodeGroup '{self.name}' violates bottom-center origin contract: "
                        f"local min_y={min_y:.6f} (expected 0.0)"
                    )
        for child in self.children:
            child.validate_origins(eps=eps)


def _euler_to_quat(rx: float, ry: float, rz: float) -> list[float]:
    cx, sx = math.cos(rx * 0.5), math.sin(rx * 0.5)
    cy, sy = math.cos(ry * 0.5), math.sin(ry * 0.5)
    cz, sz = math.cos(rz * 0.5), math.sin(rz * 0.5)
    return [
        sx * cy * cz + cx * sy * sz,
        cx * sy * cz - sx * cy * sz,
        cx * cy * sz + sx * sy * cz,
        cx * cy * cz - sx * sy * sz,
    ]


def export_glb(
    root: NodeGroup,
    palette: dict[str, MaterialColor],
    out_path: Path,
) -> dict[str, int]:
    """将 NodeGroup 树无损导出为 glTF 2.0 二进制 (.glb)，保留全部独立节点层级。"""
    root.validate_origins()

    bin_chunks = bytearray()
    buffer_views: list[dict] = []
    accessors: list[dict] = []
    materials: list[dict] = []
    mat_index: dict[str, int] = {}
    images: list[dict] = []
    textures: list[dict] = []
    samplers: list[dict] = []
    meshes: list[dict] = []
    nodes: list[dict] = []

    def pad4(buf: bytearray) -> None:
        while len(buf) % 4 != 0:
            buf.append(0)

    def ensure_alpha_texture(alpha_fade: tuple[float, float, float]) -> int:
        fade_start, fade_end, base_alpha = alpha_fade
        png_raw = _make_vertical_alpha_png(128, fade_start, fade_end, base_alpha)
        pad4(bin_chunks)
        offset = len(bin_chunks)
        bin_chunks.extend(png_raw)
        bv_idx = len(buffer_views)
        buffer_views.append({
            "buffer": 0,
            "byteOffset": offset,
            "byteLength": len(png_raw),
        })
        img_idx = len(images)
        images.append({"bufferView": bv_idx, "mimeType": "image/png"})
        if not samplers:
            samplers.append({
                "magFilter": 9729,  # LINEAR
                "minFilter": 9729,  # LINEAR
                "wrapS": 33071,     # CLAMP_TO_EDGE
                "wrapT": 33071,     # CLAMP_TO_EDGE
            })
        tex_idx = len(textures)
        textures.append({"sampler": 0, "source": img_idx})
        return tex_idx

    def ensure_mat(name: str) -> int:
        if name in mat_index:
            return mat_index[name]
        color = palette[name]
        idx = len(materials)
        mat_index[name] = idx
        pbr: dict = {
            "baseColorFactor": [float(c) for c in color.rgba],
            "metallicFactor": float(color.metallic),
            "roughnessFactor": float(color.roughness),
        }
        mat_def: dict = {
            "name": color.name,
            "pbrMetallicRoughness": pbr,
            "doubleSided": False,
        }
        if color.emissive is not None:
            mat_def["emissiveFactor"] = [float(c) for c in color.emissive]
        if color.alpha_fade is not None:
            tex_idx = ensure_alpha_texture(color.alpha_fade)
            pbr["baseColorTexture"] = {"index": tex_idx}
            mat_def["alphaMode"] = "BLEND"
            # 封闭低模厚体水带使用单面渲染（FrontSide），避免 DoubleSide 前后叠影
            mat_def["doubleSided"] = False
        elif color.rgba[3] < 0.999:
            mat_def["alphaMode"] = "BLEND"
            mat_def["doubleSided"] = True
        materials.append(mat_def)
        return idx

    def append_accessor(raw: bytes, target: int, component_type: int, acc_type: str, count: int, vmin=None, vmax=None) -> int:
        pad4(bin_chunks)
        offset = len(bin_chunks)
        bin_chunks.extend(raw)
        bv_idx = len(buffer_views)
        buffer_views.append({
            "buffer": 0,
            "byteOffset": offset,
            "byteLength": len(raw),
            "target": target,
        })
        acc = {
            "bufferView": bv_idx,
            "componentType": component_type,
            "count": count,
            "type": acc_type,
        }
        if vmin is not None and vmax is not None:
            acc["min"] = vmin
            acc["max"] = vmax
        acc_idx = len(accessors)
        accessors.append(acc)
        return acc_idx

    def visit(group: NodeGroup) -> int:
        node_def: dict = {"name": group.name}
        if group.translation != (0.0, 0.0, 0.0):
            node_def["translation"] = [float(v) for v in group.translation]
        if abs(group.rotation_x) > 1e-6 or abs(group.rotation_y) > 1e-6 or abs(group.rotation_z) > 1e-6:
            node_def["rotation"] = _euler_to_quat(group.rotation_x, group.rotation_y, group.rotation_z)
        if group.scale != (1.0, 1.0, 1.0):
            node_def["scale"] = [float(v) for v in group.scale]

        primitives: list[dict] = []
        for mat_name, bk in group.mesh.buckets.items():
            if not bk.indices:
                continue
            pos_count = len(bk.positions) // 3
            xs, ys, zs = bk.positions[0::3], bk.positions[1::3], bk.positions[2::3]
            pos_raw = struct.pack(f"<{len(bk.positions)}f", *bk.positions)
            norm_raw = struct.pack(f"<{len(bk.normals)}f", *bk.normals)
            idx_raw = struct.pack(f"<{len(bk.indices)}I", *bk.indices)

            pos_acc = append_accessor(
                pos_raw, 34962, 5126, "VEC3", pos_count,
                [min(xs), min(ys), min(zs)],
                [max(xs), max(ys), max(zs)],
            )
            norm_acc = append_accessor(norm_raw, 34962, 5126, "VEC3", pos_count)
            idx_acc = append_accessor(idx_raw, 34963, 5125, "SCALAR", len(bk.indices))

            attrs = {"POSITION": pos_acc, "NORMAL": norm_acc}
            if len(bk.uvs) == pos_count * 2:
                uv_raw = struct.pack(f"<{len(bk.uvs)}f", *bk.uvs)
                uv_acc = append_accessor(uv_raw, 34962, 5126, "VEC2", pos_count)
                attrs["TEXCOORD_0"] = uv_acc

            primitives.append({
                "attributes": attrs,
                "indices": idx_acc,
                "material": ensure_mat(mat_name),
            })

        if primitives:
            mesh_idx = len(meshes)
            meshes.append({"name": f"{group.name}_Mesh", "primitives": primitives})
            node_def["mesh"] = mesh_idx

        node_idx = len(nodes)
        nodes.append(node_def)

        if group.children:
            child_indices = [visit(c) for c in group.children]
            nodes[node_idx]["children"] = child_indices

        return node_idx

    root_idx = visit(root)
    pad4(bin_chunks)

    gltf: dict = {
        "asset": {"version": "2.0", "generator": "nongyu-island-scene-modular"},
        "scene": 0,
        "scenes": [{"name": "IslandScene", "nodes": [root_idx]}],
        "nodes": nodes,
        "meshes": meshes,
        "materials": materials,
        "accessors": accessors,
        "bufferViews": buffer_views,
        "buffers": [{"byteLength": len(bin_chunks)}],
    }
    if images:
        gltf["images"] = images
        gltf["textures"] = textures
        gltf["samplers"] = samplers

    json_bytes = json.dumps(gltf, separators=(",", ":")).encode("utf-8")
    while len(json_bytes) % 4 != 0:
        json_bytes += b" "

    total_len = 12 + 8 + len(json_bytes) + 8 + len(bin_chunks)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with out_path.open("wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, total_len))
        f.write(struct.pack("<II", len(json_bytes), 0x4E4F534A))
        f.write(json_bytes)
        f.write(struct.pack("<II", len(bin_chunks), 0x004E4942))
        f.write(bin_chunks)

    return {
        "bytes": total_len,
        "nodes": len(nodes),
        "meshes": len(meshes),
        "materials": len(materials),
    }
