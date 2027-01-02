/*
 * XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md)
 */

package com.movtery.zalithlauncher.components;

/**
 * XOYO: cầu nối Rust cho bước LOAD — giải nén gói runtime ở lần khởi động
 * đầu tiên (module LoadRust, libxoyoload). Thư viện chỉ được nạp khi lớp
 * này bị chạm tới lần đầu (đúng lúc RuntimePack giải nén lúc load), không
 * nạp lúc khởi động app và không dùng trong lúc chơi game.
 *
 * <p>Nạp thất bại (thiếu .so cho ABI, bản dev chưa build Rust...) không ném
 * ra ngoài: {@link #isAvailable()} trả false để RuntimePack rơi về đường
 * ZipInputStream cũ.
 */
public final class XoyoLoadNative {
    private static final boolean available;
    private static final Throwable loadError;

    static {
        Throwable error = null;
        try {
            System.loadLibrary("xoyoload");
        } catch (Throwable t) {
            error = t;
        }
        loadError = error;
        available = error == null;
    }

    private XoyoLoadNative() {
    }

    /** true khi libxoyoload đã nạp xong và gọi được native. */
    public static boolean isAvailable() {
        return available;
    }

    /** Lý do nạp thất bại; chỉ khác null khi {@link #isAvailable()} là false. */
    public static Throwable loadError() {
        return loadError;
    }

    /**
     * Giải nén toàn bộ zip vào destDir (tự tạo thư mục, chống zip-slip,
     * giữ quyền unix). Trả 0 khi thành công; mã khác 0 xem lib.rs của
     * LoadRust (1 zip hỏng, 2 IO, 3 entry không an toàn, 4 nội bộ).
     * Chỉ gọi khi {@link #isAvailable()} là true.
     */
    static native int extractZip(String zipPath, String destDir);

    /**
     * Sao chép song song một danh sách file từ srcRoot sang dstRoot (tự tạo
     * thư mục cha). 0 = thành công, 2 = lỗi IO, 4 = lỗi nội bộ.
     */
    static native int copyFiles(String srcRoot, String dstRoot, String[] srcRels, String[] dstRels);

    /**
     * Kiểm tra SHA-1 song song: 0 = mọi file khớp expectedSha1; số dương =
     * số file lệch; -1 = lỗi IO hoặc đầu vào lệch độ dài.
     */
    static native int verifySha1(String root, String[] rels, String[] expectedSha1);
}
