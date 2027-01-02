#!/usr/bin/env python3
"""从 Blockbench 导出的翅膀 Collada(.dae) 生成三角网格二进制(rust/src/wing_mesh.bin)。

只依赖标准库。用法：
    python3 gen_wing_mesh.py <model.dae>

输入模型为 Blockbench 方块式导出：632 个立方体、每个立方体挂在骨骼节点下，
几何与节点变换都在 Y 轴朝上的 dae 坐标中（1 单位 = 1 方块 = 16 模型像素）。
输出按渲染基重定位：
- 绕 Y 轴旋转 180°（dae 的 +Z 为背面，渲染基的 −Z 为背面）；
- 平移使翅膀根部（靠近躯干的立方体中心的平均值）位于原点，
  渲染端再把原点挂到肩背锚点上。

二进制格式（小端）：
    magic  4 字节 b"XWNG"
    version u32 = 1
    vertex_count u32
    index_count u32
    顶点 × vertex_count：pos f32×3（模型像素）、uv f32×2（64 基纹理坐标，左上为原点）、
                       normal f32×3（单位法线）
    索引 × index_count：u16（三个一组）
"""

import math
import struct
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

NS = "{http://www.collada.org/2005/11/COLLADASchema}"
OUT_PATH = Path(__file__).resolve().parent.parent / "rust" / "src" / "wing_mesh.bin"

PIXELS_PER_UNIT = 16.0
TEXTURE_SIZE = 64.0
# 根部判定：立方体中心 z 小于该值（方块单位）视为贴近躯干的根部
ROOT_Z_LIMIT = 3.0 / PIXELS_PER_UNIT

MAGIC = b"XWNG"
VERSION = 1


def mat_identity():
    return [[1.0 if i == j else 0.0 for j in range(4)] for i in range(4)]


def mat_mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def mat_translate(v):
    m = mat_identity()
    m[0][3], m[1][3], m[2][3] = v
    return m


def mat_scale(v):
    m = mat_identity()
    m[0][0], m[1][1], m[2][2] = v
    return m


def mat_rotate_axis(axis, degrees):
    x, y, z = axis
    length = math.sqrt(x * x + y * y + z * z)
    if length == 0.0 or degrees == 0.0:
        return mat_identity()
    x, y, z = x / length, y / length, z / length
    c = math.cos(math.radians(degrees))
    s = math.sin(math.radians(degrees))
    t = 1.0 - c
    return [
        [t * x * x + c, t * x * y - s * z, t * x * z + s * y, 0.0],
        [t * x * y + s * z, t * y * y + c, t * y * z - s * x, 0.0],
        [t * x * z - s * y, t * y * z + s * x, t * z * z + c, 0.0],
        [0.0, 0.0, 0.0, 1.0],
    ]


def mat_apply_point(m, p):
    x, y, z = p
    return (
        m[0][0] * x + m[0][1] * y + m[0][2] * z + m[0][3],
        m[1][0] * x + m[1][1] * y + m[1][2] * z + m[1][3],
        m[2][0] * x + m[2][1] * y + m[2][2] * z + m[2][3],
    )


def mat_apply_vector(m, v):
    x, y, z = v
    return (
        m[0][0] * x + m[0][1] * y + m[0][2] * z,
        m[1][0] * x + m[1][1] * y + m[1][2] * z,
        m[2][0] * x + m[2][1] * y + m[2][2] * z,
    )


def normalize(v):
    length = math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
    if length == 0.0:
        return v
    return (v[0] / length, v[1] / length, v[2] / length)


def floats(text):
    return [float(x) for x in text.split()]


def local_matrix(node):
    """按 dae 节点子元素的声明顺序复合局部变换（与 Collada 规范一致）。"""
    m = mat_identity()
    for el in node:
        tag = el.tag.replace(NS, "")
        if tag == "matrix":
            values = floats(el.text)
            m = mat_mul(m, [values[i * 4:(i + 1) * 4] for i in range(4)])
        elif tag == "translate":
            m = mat_mul(m, mat_translate(floats(el.text)))
        elif tag == "scale":
            m = mat_mul(m, mat_scale(floats(el.text)))
        elif tag == "rotate":
            values = floats(el.text)
            m = mat_mul(m, mat_rotate_axis(values[:3], values[3]))
    return m


def read_geometries(root):
    geometries = {}
    for geom in root.iter(NS + "geometry"):
        mesh = geom.find(NS + "mesh")
        sources = {}
        for src in mesh.findall(NS + "source"):
            sources[src.get("id")] = floats(src.find(NS + "float_array").text)
        position_source = mesh.find(NS + "vertices").find(NS + "input").get("source")[1:]
        positions = sources[position_source]
        poly = mesh.find(NS + "polylist")
        inputs = {i.get("semantic"): i for i in poly.findall(NS + "input")}
        stride = max(int(i.get("offset")) for i in inputs.values()) + 1
        normals = sources[inputs["NORMAL"].get("source")[1:]]
        uvs = sources[inputs["TEXCOORD"].get("source")[1:]]
        counts = [int(x) for x in poly.find(NS + "vcount").text.split()]
        indices = [int(x) for x in poly.find(NS + "p").text.split()]
        geometries[geom.get("id")] = {
            "positions": positions,
            "normals": normals,
            "uvs": uvs,
            "counts": counts,
            "indices": indices,
            "stride": stride,
        }
    return geometries


def collect_instances(root):
    scene = root.find(".//" + NS + "library_visual_scenes/" + NS + "visual_scene")
    instances = []

    def walk(node, parent):
        world = mat_mul(parent, local_matrix(node))
        for ig in node.findall(NS + "instance_geometry"):
            instances.append((ig.get("url")[1:], world))
        for child in node.findall(NS + "node"):
            walk(child, world)

    for node in scene.findall(NS + "node"):
        walk(node, mat_identity())
    return instances


def bake(dae_path):
    root = ET.parse(dae_path).getroot()
    geometries = read_geometries(root)
    instances = collect_instances(root)

    # 第一遍：立方体中心（方块单位）用于定位根部
    cube_centers = []
    for url, world in instances:
        geom = geometries[url]
        pts = [
            mat_apply_point(world, tuple(geom["positions"][i * 3:i * 3 + 3]))
            for i in range(len(geom["positions"]) // 3)
        ]
        cube_centers.append(tuple(sum(p[k] for p in pts) / len(pts) for k in range(3)))
    roots = [c for c in cube_centers if c[2] < ROOT_Z_LIMIT]
    if not roots:
        raise SystemExit("no root cubes found; check the model orientation")
    root_dae = tuple(sum(c[k] for c in roots) / len(roots) for k in range(3))

    # 基变换：绕 Y 轴 180°，平移使根部落在原点（均在方块单位内完成，最后放大到像素）
    flip = mat_rotate_axis((0.0, 1.0, 0.0), 180.0)

    def to_render(p):
        q = mat_apply_point(flip, p)
        r = mat_apply_point(flip, root_dae)
        return (q[0] - r[0], q[1] - r[1], q[2] - r[2])

    vertices = []
    indices = []
    inward_faces = 0
    for instance_index, (url, world) in enumerate(instances):
        geom = geometries[url]
        stride = geom["stride"]
        normal_world_m = world
        positions = geom["positions"]
        normals = geom["normals"]
        uvs = geom["uvs"]
        cursor = 0
        for count in geom["counts"]:
            poly = geom["indices"][cursor:cursor + count * stride]
            cursor += count * stride
            if count != 4:
                raise SystemExit(f"expected quads, got a {count}-gon")
            base = len(vertices)
            face_normal_dae = normalize(
                mat_apply_vector(world, tuple(normals[poly[1] * 3:poly[1] * 3 + 3]))
            )
            face_center = tuple(
                sum(
                    mat_apply_point(world, tuple(positions[poly[c * stride] * 3:poly[c * stride] * 3 + 3]))[k]
                    for c in range(4)
                ) / 4.0
                for k in range(3)
            )
            cube_center = cube_centers[instance_index]
            outward = sum(
                (face_center[k] - cube_center[k]) * face_normal_dae[k] for k in range(3)
            )
            if outward <= 0.0:
                inward_faces += 1
            for corner in range(4):
                pi = poly[corner * stride + 0]
                ni = poly[corner * stride + 1]
                ti = poly[corner * stride + 2]
                world_pos = mat_apply_point(world, tuple(positions[pi * 3:pi * 3 + 3]))
                pos = to_render(world_pos)
                nrm = normalize(
                    mat_apply_vector(
                        normal_world_m, tuple(normals[ni * 3:ni * 3 + 3])
                    )
                )
                nrm = mat_apply_vector(flip, nrm)
                u = uvs[ti * 2] * TEXTURE_SIZE
                v = (1.0 - uvs[ti * 2 + 1]) * TEXTURE_SIZE
                vertices.append(
                    (
                        tuple(c * PIXELS_PER_UNIT for c in pos),
                        (u, v),
                        nrm,
                    )
                )
            # 四边形拆成两个三角形（渲染端双面绘制，不依赖绕序）
            for a, b, c in ((0, 1, 2), (0, 2, 3)):
                indices.extend((base + a, base + b, base + c))

    if inward_faces:
        # 背面剔除依赖法线朝外；若出现朝内的面，说明导出约定变了，需要先核对
        raise SystemExit(f"{inward_faces} faces have inward normals")

    if len(vertices) > 0xFFFF:
        raise SystemExit("too many vertices for u16 indices")

    out = bytearray()
    out += MAGIC
    out += struct.pack("<III", VERSION, len(vertices), len(indices))
    for pos, uv, nrm in vertices:
        out += struct.pack("<3f2f3f", *pos, *uv, *nrm)
    out += struct.pack(f"<{len(indices)}H", *indices)

    lo = [min(v[0][k] for v in vertices) for k in range(3)]
    hi = [max(v[0][k] for v in vertices) for k in range(3)]
    print(f"cubes: {len(instances)}  triangles: {len(indices) // 3}  vertices: {len(vertices)}")
    print(f"root cubes: {len(roots)}  root (dae, blocks): {tuple(round(c, 4) for c in root_dae)}")
    print(f"render-basis bounds (px, root at origin): min {tuple(round(c, 2) for c in lo)} max {tuple(round(c, 2) for c in hi)}")
    return bytes(out)


def main():
    if len(sys.argv) != 2:
        print(__doc__)
        raise SystemExit(2)
    data = bake(Path(sys.argv[1]))
    OUT_PATH.write_bytes(data)
    print(f"wrote {OUT_PATH} ({len(data)} bytes)")


if __name__ == "__main__":
    main()
