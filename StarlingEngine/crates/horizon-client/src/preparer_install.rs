//! Commit prepared resources without deleting the last installation before the rename succeeds.
use std::{fs, io, path::Path};

/// `rename(2)`'s EXDEV: the two paths are on different storage devices. A phone keeps the
/// preparer's work in the app's own folder and the game's resources on the shared storage, which
/// are separate mounts, so a plain rename is refused ("Cross-device link (os error 18)").
const EXDEV: i32 = 18;

/// Move `from` to `to`, like [`fs::rename`], but across storage devices: the tree is copied and
/// then the original goes. Only that error falls back: a rename that fails for any other reason
/// keeps its meaning (a missing folder, no permission).
fn move_dir(from: &Path, to: &Path) -> io::Result<()> {
    match fs::rename(from, to) {
        Err(e) if e.raw_os_error() == Some(EXDEV) => {
            if let Err(copy) = copy_dir(from, to) {
                // What was copied is half a resource folder: it must not be left as one.
                let _ = fs::remove_dir_all(to);
                return Err(copy);
            }
            fs::remove_dir_all(from)
        }
        result => result,
    }
}

/// Copy the folder tree `from` into `to`, which is made.
fn copy_dir(from: &Path, to: &Path) -> io::Result<()> {
    if !fs::symlink_metadata(from)?.is_dir() {
        return Err(io::Error::new(
            io::ErrorKind::InvalidInput,
            format!("{} is not a folder", from.display()),
        ));
    }
    fs::create_dir_all(to)?;
    for entry in fs::read_dir(from)? {
        let entry = entry?;
        let source = entry.path();
        let target = to.join(entry.file_name());
        let kind = entry.file_type()?;
        if kind.is_dir() {
            copy_dir(&source, &target)?;
        } else if kind.is_symlink() {
            copy_symlink(&source, &target)?;
        } else {
            fs::copy(&source, &target)?;
        }
    }
    Ok(())
}

#[cfg(unix)]
fn copy_symlink(from: &Path, to: &Path) -> io::Result<()> {
    std::os::unix::fs::symlink(fs::read_link(from)?, to)
}

#[cfg(not(unix))]
fn copy_symlink(from: &Path, to: &Path) -> io::Result<()> {
    fs::copy(from, to).map(drop)
}

/// APK updates may remove/rename original Java sources. Do not leave those in
/// the bundle key, but retain the preparer's independent `.local` work cache.
pub(super) fn reset_kit_sources(dir: &Path) -> Result<(), String> {
    for name in ["mods", "crates", "exporters"] {
        let path = dir.join(name);
        match fs::symlink_metadata(&path) {
            Ok(metadata) => {
                let result = if metadata.is_dir() && !metadata.is_symlink() {
                    fs::remove_dir_all(&path)
                } else {
                    fs::remove_file(&path)
                };
                result.map_err(|e| format!("Cannot refresh preparer sources: {e}"))?;
            }
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => {}
            Err(e) => return Err(e.to_string()),
        }
    }
    Ok(())
}

pub(super) fn activate(made: &Path, destination: &Path) -> Result<(), String> {
    if made == destination {
        return Ok(());
    }
    let parent = destination
        .parent()
        .ok_or("Resource folder has no parent")?;
    let name = destination
        .file_name()
        .ok_or("Resource folder has no name")?
        .to_string_lossy();
    let backup = parent.join(format!(".{name}.starling-previous"));
    fs::create_dir_all(parent).map_err(|e| e.to_string())?;
    // Recover a stop between moving the old folder and publishing the new one.
    if backup.exists() && !destination.exists() {
        move_dir(&backup, destination)
            .map_err(|e| format!("Cannot restore previous resources: {e}"))?;
    }
    if backup.exists() {
        fs::remove_dir_all(&backup)
            .map_err(|e| format!("Cannot retire previous resource backup: {e}"))?;
    }
    let previous = destination.exists();
    if previous {
        fs::rename(destination, &backup)
            .map_err(|e| format!("Cannot preserve previous resources: {e}"))?;
    }
    if let Err(error) = move_dir(made, destination) {
        if previous && let Err(restore) = fs::rename(&backup, destination) {
            return Err(format!(
                "Cannot activate resources: {error}; previous resources remain at {} (restore failed: {restore})",
                backup.display()
            ));
        }
        return Err(format!(
            "Cannot activate resources: {error}; previous resources preserved"
        ));
    }
    if previous && let Err(error) = fs::remove_dir_all(&backup) {
        log::warn!("Resources installed; old resource backup could not be removed: {error}");
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    fn root() -> std::path::PathBuf {
        let path = std::env::temp_dir().join(format!(
            "starling-resource-swap-{}-{}",
            std::process::id(),
            std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .unwrap()
                .as_nanos()
        ));
        fs::create_dir_all(&path).unwrap();
        path
    }
    #[test]
    fn apk_source_refresh_removes_old_inputs_but_keeps_work_cache() {
        let dir = root();
        for name in ["mods", "crates", "exporters", ".local"] {
            fs::create_dir(dir.join(name)).unwrap();
            fs::write(dir.join(name).join("old"), name).unwrap();
        }
        reset_kit_sources(&dir).unwrap();
        assert_eq!(fs::read(dir.join(".local/old")).unwrap(), b".local");
        for name in ["mods", "crates", "exporters"] {
            assert!(!dir.join(name).exists());
        }
        reset_kit_sources(&dir).unwrap();
        fs::remove_dir_all(dir).unwrap();
    }
    #[test]
    fn failed_publish_restores_old_resources_and_a_retry_replaces_them() {
        let dir = root();
        let target = dir.join("resources");
        let made = dir.join("prepared");
        fs::create_dir(&target).unwrap();
        fs::write(target.join("kept"), "old resources").unwrap();
        assert!(activate(&made, &target).is_err());
        assert_eq!(
            fs::read_to_string(target.join("kept")).unwrap(),
            "old resources"
        );
        fs::create_dir(&made).unwrap();
        fs::write(made.join("ready"), "new resources").unwrap();
        activate(&made, &target).unwrap();
        assert_eq!(
            fs::read_to_string(target.join("ready")).unwrap(),
            "new resources"
        );
        assert!(!made.exists());
        assert!(!dir.join(".resources.starling-previous").exists());
        fs::remove_dir_all(dir).unwrap();
    }
    #[test]
    fn a_move_takes_the_whole_tree() {
        let dir = root();
        let from = dir.join("from");
        fs::create_dir_all(from.join("nested")).unwrap();
        fs::write(from.join("nested/file"), "new resources").unwrap();
        let to = dir.join("to");
        move_dir(&from, &to).unwrap();
        assert_eq!(
            fs::read_to_string(to.join("nested/file")).unwrap(),
            "new resources"
        );
        assert!(!from.exists());
        fs::remove_dir_all(dir).unwrap();
    }
    /// The app's folder and the shared storage are different devices: CI's own `/dev/shm` stands
    /// in for the second one, so the copy fallback runs for real here. Skipped where the two are
    /// the same device or where `/dev/shm` is not there.
    #[cfg(target_os = "linux")]
    #[test]
    fn a_move_across_devices_copies_the_tree() {
        use std::os::unix::fs::MetadataExt;
        let shared = Path::new("/dev/shm");
        let dir = root();
        let different_device = fs::metadata(shared)
            .and_then(|shared| fs::metadata(&dir).map(|own| shared.dev() != own.dev()))
            .unwrap_or(false);
        if !different_device {
            fs::remove_dir_all(dir).unwrap();
            return;
        }
        let from = dir.join("from");
        fs::create_dir_all(from.join("nested")).unwrap();
        fs::write(from.join("nested/file"), "new resources").unwrap();
        let to = shared.join(format!(
            "starling-move-{}-{}",
            std::process::id(),
            dir.file_name().unwrap().to_string_lossy()
        ));
        move_dir(&from, &to).unwrap();
        assert_eq!(
            fs::read_to_string(to.join("nested/file")).unwrap(),
            "new resources"
        );
        assert!(!from.exists());
        fs::remove_dir_all(&to).unwrap();
        fs::remove_dir_all(dir).unwrap();
    }
    #[test]
    fn interrupted_swap_restores_before_a_failed_retry() {
        let dir = root();
        let target = dir.join("resources");
        let backup = dir.join(".resources.starling-previous");
        fs::create_dir(&backup).unwrap();
        fs::write(backup.join("kept"), "last working resources").unwrap();
        assert!(activate(&dir.join("missing"), &target).is_err());
        assert_eq!(
            fs::read_to_string(target.join("kept")).unwrap(),
            "last working resources"
        );
        fs::remove_dir_all(dir).unwrap();
    }
}
