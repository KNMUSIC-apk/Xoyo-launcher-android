//! XOYO: 翅膀三维网格。
//!
//! 几何由 `tools/gen_wing_mesh.py` 从 Blockbench 导出的 Collada 烘焙：
//! 渲染基（模型面向 +Z，背面为 −Z），根部位于原点，单位为模型像素。
//! 三款翅膀共用同一几何，只替换 64 基纹理，因此网格启动后只解析一次。

use glam::{Vec2, Vec3};
use std::sync::OnceLock;

const MESH_BIN: &[u8] = include_bytes!("wing_mesh.bin");
const MAGIC: &[u8; 4] = b"XWNG";
const VERSION: u32 = 1;
const HEADER_LEN: usize = 16;
/// pos f32×3 + uv f32×2 + normal f32×3
const VERTEX_LEN: usize = 32;

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct WingVertex {
    /// 渲染基、根部为原点的模型像素坐标
    pub pos: Vec3,
    /// 64 基纹理坐标（左上为原点）
    pub uv: Vec2,
    pub normal: Vec3,
}

pub struct WingMesh {
    pub vertices: Vec<WingVertex>,
    /// 三个一组的顶点索引
    pub indices: Vec<u16>,
}

impl WingMesh {
    fn parse(bytes: &[u8]) -> Result<Self, String> {
        if bytes.len() < HEADER_LEN || &bytes[..4] != MAGIC {
            return Err("wing mesh: bad magic".into());
        }
        let u32_at = |o: usize| u32::from_le_bytes(bytes[o..o + 4].try_into().unwrap());
        let f32_at = |o: usize| f32::from_le_bytes(bytes[o..o + 4].try_into().unwrap());
        if u32_at(4) != VERSION {
            return Err("wing mesh: unsupported version".into());
        }
        let vertex_count = u32_at(8) as usize;
        let index_count = u32_at(12) as usize;
        let expected = HEADER_LEN + vertex_count * VERTEX_LEN + index_count * 2;
        if bytes.len() != expected || index_count % 3 != 0 {
            return Err("wing mesh: size mismatch".into());
        }
        let vertices = (0..vertex_count)
            .map(|i| {
                let o = HEADER_LEN + i * VERTEX_LEN;
                WingVertex {
                    pos: Vec3::new(f32_at(o), f32_at(o + 4), f32_at(o + 8)),
                    uv: Vec2::new(f32_at(o + 12), f32_at(o + 16)),
                    normal: Vec3::new(f32_at(o + 20), f32_at(o + 24), f32_at(o + 28)),
                }
            })
            .collect::<Vec<_>>();
        let base = HEADER_LEN + vertex_count * VERTEX_LEN;
        let indices = (0..index_count)
            .map(|i| u16::from_le_bytes([bytes[base + 2 * i], bytes[base + 2 * i + 1]]))
            .collect::<Vec<_>>();
        if indices.iter().any(|&i| i as usize >= vertex_count) {
            return Err("wing mesh: index out of range".into());
        }
        Ok(Self { vertices, indices })
    }
}

/// 全局共享的翅膀网格（首次使用时解析，内嵌数据在编译期固定）。
pub fn mesh() -> &'static WingMesh {
    static MESH: OnceLock<WingMesh> = OnceLock::new();
    MESH.get_or_init(|| WingMesh::parse(MESH_BIN).expect("bundled wing mesh is valid"))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn bundled_mesh_matches_baked_counts() {
        let m = mesh();
        // 632 个立方体 × 6 面 × 2 三角形
        assert_eq!(m.vertices.len(), 632 * 24);
        assert_eq!(m.indices.len(), 632 * 12 * 3);
    }

    #[test]
    fn normals_are_unit_length() {
        for v in &mesh().vertices {
            assert!((v.normal.length() - 1.).abs() < 1e-3, "normal {:?}", v.normal);
        }
    }

    #[test]
    fn rejects_corrupt_blob() {
        assert!(WingMesh::parse(b"nope").is_err());
        let mut bytes = MESH_BIN.to_vec();
        bytes.truncate(bytes.len() - 2);
        assert!(WingMesh::parse(&bytes).is_err());
    }
}
