//! XOYO: lõi giải nén zip bằng Rust cho bước LOAD (JNI binding của
//! `com.movtery.zalithlauncher.components.XoyoLoadNative`).
//!
//! Chỉ được nạp và gọi ở bước load đầu tiên — giải nén gói runtime trong
//! `RuntimePack` — chứ không tham gia đường chơi game. So với
//! `ZipInputStream.copyTo` cũ: đọc mục lục trung tâm của zip, giải nén
//! song song tối đa 4 luồng trên các entry độc lập, buffer ghi 256KB và
//! giữ nguyên quyền unix (file thực thi JRE cần +x).
//!
//! Mã trả về: 0 = OK, 1 = zip hỏng, 2 = lỗi IO, 3 = entry không an toàn
//! (zip-slip), 4 = lỗi nội bộ/panic đã thu hồi.

use std::fs::File;
use std::io::{Read, Write};
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::{Path, PathBuf};

use rayon::prelude::*;
use std::sync::atomic::{AtomicBool, AtomicI32, Ordering};

const OK: i32 = 0;
const ERR_INVALID_ZIP: i32 = 1;
const ERR_IO: i32 = 2;
const ERR_UNSAFE_ENTRY: i32 = 3;
const ERR_INTERNAL: i32 = 4;

fn extract_one(zip_path: &str, dest_dir: &Path, index: usize) -> Result<(), i32> {
    let file = File::open(zip_path).map_err(|_| ERR_IO)?;
    let mut archive = zip::ZipArchive::new(file).map_err(|_| ERR_INVALID_ZIP)?;
    let mut entry = archive.by_index(index).map_err(|_| ERR_INVALID_ZIP)?;

    // enclosed_name() đã lọc mọi thành phần "..", root và tiền tố ổ đĩa:
    // entry không lọt qua được đường tương đối an toàn thì coi là zip-slip.
    let rel: PathBuf = entry.enclosed_name().ok_or(ERR_UNSAFE_ENTRY)?;
    let out_path = dest_dir.join(&rel);

    if entry.is_dir() {
        std::fs::create_dir_all(&out_path).map_err(|_| ERR_IO)?;
        return Ok(());
    }
    if let Some(parent) = out_path.parent() {
        std::fs::create_dir_all(parent).map_err(|_| ERR_IO)?;
    }
    let mode = entry.unix_mode();
    {
        let mut out = File::create(&out_path).map_err(|_| ERR_IO)?;
        let mut buf = vec![0u8; 256 * 1024];
        loop {
            let n = entry.read(&mut buf).map_err(|_| ERR_IO)?;
            if n == 0 {
                break;
            }
            out.write_all(&buf[..n]).map_err(|_| ERR_IO)?;
        }
        out.flush().map_err(|_| ERR_IO)?;
    }
    #[cfg(unix)]
    if let Some(m) = mode {
        use std::os::unix::fs::PermissionsExt;
        let _ = std::fs::set_permissions(
            &out_path,
            std::fs::Permissions::from_mode(m & 0o7777),
        );
    }
    Ok(())
}

fn extract_all(zip_path: &str, dest_dir: &Path) -> Result<(), i32> {
    std::fs::create_dir_all(dest_dir).map_err(|_| ERR_IO)?;
    let file = File::open(zip_path).map_err(|_| ERR_IO)?;
    let archive = zip::ZipArchive::new(file).map_err(|_| ERR_INVALID_ZIP)?;
    let count = archive.len();
    drop(archive);

    // Tối đa 4 luồng: đủ tận dụng CPU giải nén mà không tranh chấp ghi
    // trên flash của máy yếu. Mỗi entry mở archive riêng ở chế độ đọc.
    let threads = std::thread::available_parallelism()
        .map(|n| n.get())
        .unwrap_or(1)
        .clamp(1, 4);
    let pool = rayon::ThreadPoolBuilder::new()
        .num_threads(threads)
        .build()
        .map_err(|_| ERR_INTERNAL)?;
    let indexes: Vec<usize> = (0..count).collect();
    pool.install(|| {
        indexes
            .par_iter()
            .try_for_each(|&idx| extract_one(zip_path, dest_dir, idx))
    })
}

#[no_mangle]
pub extern "system" fn Java_com_movtery_zalithlauncher_components_XoyoLoadNative_extractZip<'local>(
    mut env: jni::JNIEnv<'local>,
    _class: jni::objects::JClass,
    zip_path: jni::objects::JString<'local>,
    dest_dir: jni::objects::JString<'local>,
) -> jni::sys::jint {
    let zip_path: String = match env.get_string(&zip_path) {
        Ok(s) => s.to_string_lossy().into_owned(),
        Err(_) => return ERR_INTERNAL,
    };
    let dest_dir: String = match env.get_string(&dest_dir) {
        Ok(s) => s.to_string_lossy().into_owned(),
        Err(_) => return ERR_INTERNAL,
    };
    let dest = PathBuf::from(dest_dir);
    match catch_unwind(AssertUnwindSafe(|| extract_all(&zip_path, &dest))) {
        Ok(Ok(())) => OK,
        Ok(Err(code)) => code,
        Err(_) => ERR_INTERNAL,
    }
}

// ---------------------------------------------------------------------------
// Đoạn bấm Chơi -> mở JVM: sao chép component và kiểm tra SHA-1 song song.
// Cả hai lối đều chạy trên launcher process (trước khi JVM bật), không nằm
// trong tiến trình game. Mã lỗi dùng chung với extractZip ở trên.

fn make_pool() -> Result<rayon::ThreadPool, i32> {
    let threads = std::thread::available_parallelism()
        .map(|n| n.get())
        .unwrap_or(1)
        .clamp(1, 4);
    rayon::ThreadPoolBuilder::new()
        .num_threads(threads)
        .build()
        .map_err(|_| ERR_INTERNAL)
}

fn read_string_array(env: &mut jni::JNIEnv, arr: &jni::objects::JObjectArray) -> Result<Vec<String>, i32> {
    let len = env.get_array_length(arr).map_err(|_| ERR_INTERNAL)? as usize;
    let mut out = Vec::with_capacity(len);
    for i in 0..len {
        let obj = env
            .get_object_array_element(arr, i as i32)
            .map_err(|_| ERR_INTERNAL)?;
        let js = jni::objects::JString::from(obj);
        out.push(
            env.get_string(&js)
                .map_err(|_| ERR_INTERNAL)?
                .to_string_lossy()
                .into_owned(),
        );
    }
    Ok(out)
}

fn copy_one(src: &Path, dst: &Path) -> Result<(), i32> {
    if let Some(parent) = dst.parent() {
        std::fs::create_dir_all(parent).map_err(|_| ERR_IO)?;
    }
    let mut reader = File::open(src).map_err(|_| ERR_IO)?;
    let mut writer = File::create(dst).map_err(|_| ERR_IO)?;
    let mut buf = vec![0u8; 256 * 1024];
    loop {
        let n = reader.read(&mut buf).map_err(|_| ERR_IO)?;
        if n == 0 {
            break;
        }
        writer.write_all(&buf[..n]).map_err(|_| ERR_IO)?;
    }
    writer.flush().map_err(|_| ERR_IO)?;
    Ok(())
}

fn copy_files_inner(src_root: &Path, dst_root: &Path, srcs: &[String], dsts: &[String]) -> i32 {
    if srcs.len() != dsts.len() {
        return ERR_INTERNAL;
    }
    let pool = match make_pool() {
        Ok(p) => p,
        Err(code) => return code,
    };
    let failed = AtomicBool::new(false);
    pool.install(|| {
        (0..srcs.len()).into_par_iter().for_each(|i| {
            if copy_one(&src_root.join(&srcs[i]), &dst_root.join(&dsts[i])).is_err() {
                failed.store(true, Ordering::Relaxed);
            }
        });
    });
    if failed.load(Ordering::Relaxed) {
        ERR_IO
    } else {
        OK
    }
}

fn sha1_hex(path: &Path) -> Result<String, i32> {
    use sha1::{Digest, Sha1};
    let mut file = File::open(path).map_err(|_| ERR_IO)?;
    let mut hasher = Sha1::new();
    let mut buf = vec![0u8; 256 * 1024];
    loop {
        let n = file.read(&mut buf).map_err(|_| ERR_IO)?;
        if n == 0 {
            break;
        }
        hasher.update(&buf[..n]);
    }
    Ok(hasher
        .finalize()
        .iter()
        .map(|b| format!("{:02x}", b))
        .collect())
}

/// 0 = mọi file khớp kỳ vọng; >0 = số file lệch SHA-1; -1 = lỗi IO/lệch độ dài.
fn verify_sha1_inner(root: &Path, rels: &[String], expected: &[String]) -> i32 {
    if rels.len() != expected.len() {
        return -1;
    }
    let pool = match make_pool() {
        Ok(p) => p,
        Err(_) => return -1,
    };
    let mismatches = AtomicI32::new(0);
    let io_failed = AtomicBool::new(false);
    pool.install(|| {
        (0..rels.len()).into_par_iter().for_each(|i| {
            match sha1_hex(&root.join(&rels[i])) {
                Ok(hex) => {
                    if !hex.eq_ignore_ascii_case(expected[i].trim()) {
                        mismatches.fetch_add(1, Ordering::Relaxed);
                    }
                }
                Err(_) => io_failed.store(true, Ordering::Relaxed),
            }
        });
    });
    if io_failed.load(Ordering::Relaxed) {
        -1
    } else {
        mismatches.load(Ordering::Relaxed)
    }
}

#[no_mangle]
pub extern "system" fn Java_com_movtery_zalithlauncher_components_XoyoLoadNative_copyFiles<'local>(
    mut env: jni::JNIEnv<'local>,
    _class: jni::objects::JClass,
    src_root: jni::objects::JString<'local>,
    dst_root: jni::objects::JString<'local>,
    src_rels: jni::objects::JObjectArray<'local>,
    dst_rels: jni::objects::JObjectArray<'local>,
) -> jni::sys::jint {
    let src_root = match env.get_string(&src_root) {
        Ok(s) => s.to_string_lossy().into_owned(),
        Err(_) => return ERR_INTERNAL,
    };
    let dst_root = match env.get_string(&dst_root) {
        Ok(s) => s.to_string_lossy().into_owned(),
        Err(_) => return ERR_INTERNAL,
    };
    let srcs = match read_string_array(&mut env, &src_rels) {
        Ok(v) => v,
        Err(_) => return ERR_INTERNAL,
    };
    let dsts = match read_string_array(&mut env, &dst_rels) {
        Ok(v) => v,
        Err(_) => return ERR_INTERNAL,
    };
    let src_path = PathBuf::from(src_root);
    let dst_path = PathBuf::from(dst_root);
    match catch_unwind(AssertUnwindSafe(|| {
        copy_files_inner(&src_path, &dst_path, &srcs, &dsts)
    })) {
        Ok(code) => code,
        Err(_) => ERR_INTERNAL,
    }
}

#[no_mangle]
pub extern "system" fn Java_com_movtery_zalithlauncher_components_XoyoLoadNative_verifySha1<'local>(
    mut env: jni::JNIEnv<'local>,
    _class: jni::objects::JClass,
    root: jni::objects::JString<'local>,
    rels: jni::objects::JObjectArray<'local>,
    expected: jni::objects::JObjectArray<'local>,
) -> jni::sys::jint {
    let root_str = match env.get_string(&root) {
        Ok(s) => s.to_string_lossy().into_owned(),
        Err(_) => return -1,
    };
    let (rels, expected) = match (
        read_string_array(&mut env, &rels),
        read_string_array(&mut env, &expected),
    ) {
        (Ok(a), Ok(b)) => (a, b),
        _ => return -1,
    };
    let root_path = PathBuf::from(root_str);
    match catch_unwind(AssertUnwindSafe(|| {
        verify_sha1_inner(&root_path, &rels, &expected)
    })) {
        Ok(code) => code,
        Err(_) => -1,
    }
}
