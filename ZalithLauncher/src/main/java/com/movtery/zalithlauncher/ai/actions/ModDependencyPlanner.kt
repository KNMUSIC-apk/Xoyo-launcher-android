/* XOYO Launcher, GPL-3.0-or-later; see NOTICE.md. */
package com.movtery.zalithlauncher.ai.actions

/** Resolves metadata only. A plan does not authorize downloading or installing. */
object ModDependencyPlanner {
    class Unresolved(message: String) : Exception(message)
    private const val MAX_PROJECTS = 30

    suspend fun resolve(
        root: ModrinthPlanCandidate,
        byProject: suspend (String) -> ModrinthPlanCandidate?,
        byVersion: suspend (String) -> ModrinthPlanCandidate?,
    ): List<ModrinthPlanCandidate> {
        val pending = ArrayDeque<ModrinthPlanCandidate>()
        val selected = linkedMapOf<String, ModrinthPlanCandidate>()
        val incompatible = mutableListOf<ModrinthDependency>()
        var lookups = 0
        pending.add(root)
        while (pending.isNotEmpty()) {
            val item = pending.removeFirst()
            val prior = selected[item.projectId]
            if (prior != null) {
                if (prior.versionId != item.versionId) throw Unresolved("Các phụ thuộc yêu cầu những bản khác nhau của cùng một mod.")
                continue
            }
            if (selected.size >= MAX_PROJECTS) throw Unresolved("Quá nhiều phụ thuộc; không thể lập kế hoạch tự động.")
            if (selected.values.any { it.fileName.equals(item.fileName, ignoreCase = true) }) throw Unresolved("Các mod có tên file trùng nhau.")
            selected[item.projectId] = item
            for (dependency in item.dependencies) when (dependency.kind.uppercase()) {
                "REQUIRED" -> {
                    val project = dependency.projectId
                    val version = dependency.versionId
                    if (project != null && !ModrinthPlanning.validId(project) || version != null && !ModrinthPlanning.validId(version))
                        throw Unresolved("ID phụ thuộc không hợp lệ.")
                    if (project == null && version == null) throw Unresolved("Phụ thuộc bên ngoài không có ID Modrinth.")
                    if (++lookups > 60) throw Unresolved("Quá nhiều yêu cầu phụ thuộc.")
                    val resolved = (if (version != null) byVersion(version) else byProject(project!!))
                        ?: throw Unresolved("Không tìm thấy phụ thuộc tương thích.")
                    if ((project != null && resolved.projectId != project) || (version != null && resolved.versionId != version))
                        throw Unresolved("Metadata phụ thuộc không khớp.")
                    pending.add(resolved)
                }
                "INCOMPATIBLE" -> {
                    if (dependency.projectId == null && dependency.versionId == null)
                        throw Unresolved("Không thể kiểm tra khai báo xung đột bên ngoài.")
                    incompatible.add(dependency)
                }
                "OPTIONAL", "EMBEDDED" -> Unit
                else -> throw Unresolved("Loại phụ thuộc không được hỗ trợ: ${dependency.kind}.")
            }
        }
        if (incompatible.any { d -> selected.values.any { item ->
                (d.versionId != null && d.versionId == item.versionId) ||
                    (d.versionId == null && d.projectId != null && d.projectId == item.projectId)
            } }) throw Unresolved("Các mod trong kế hoạch được khai báo không tương thích.")
        return selected.values.toList()
    }
}
