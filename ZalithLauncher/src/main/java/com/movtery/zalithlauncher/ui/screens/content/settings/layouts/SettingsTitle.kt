/* XOYO Launcher (bản chỉnh sửa của ZalithLauncher2, GPL-3.0; xem NOTICE.md) */
package com.movtery.zalithlauncher.ui.screens.content.settings.layouts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.components.TitleAndSummary

/** Biểu tượng theo chức năng cho các tùy chọn sảnh và mục cài đặt dùng chung. */
@Composable
fun SettingsTitleAndSummary(
    modifier: Modifier = Modifier,
    title: String,
    summary: String? = null,
    titleStyle: TextStyle = MaterialTheme.typography.titleSmall,
    summaryStyle: TextStyle = MaterialTheme.typography.labelSmall,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val icons = remember(context, configuration) { listOf(
        R.string.versions_config_isolation_title to R.drawable.ic_folder_outlined,
        R.string.versions_config_renderer to R.drawable.ic_video_settings,
        R.string.versions_config_vulkan_driver to R.drawable.ic_extension_outlined,
        R.string.versions_config_control to R.drawable.ic_sports_esports_outlined,
        R.string.versions_config_game_args_title to R.drawable.ic_terminal_outlined,
        R.string.versions_config_auto_join_server_ip_title to R.drawable.ic_dns_outlined,
        R.string.versions_config_vibrate_kind_title to R.drawable.ic_mobile_rotate_filled,
        R.string.versions_config_vibrate_duration_title to R.drawable.ic_schedule_outlined,
        R.string.game_vulkan_check_title to R.drawable.ic_check,
        R.string.versions_config_microphone_check_title to R.drawable.ic_audio_file_filled,
        R.string.settings_launcher_color_theme_title to R.drawable.ic_format_paint_outlined,
        R.string.settings_launcher_dark_mode_title to R.drawable.ic_lightbulb,
        R.string.settings_launcher_language to R.drawable.ic_public,
        R.string.settings_launcher_festivals_effects_title to R.drawable.ic_star_filled,
        R.string.settings_launcher_liquid_glass_title to R.drawable.ic_style_outlined,
        R.string.settings_launcher_full_screen_title to R.drawable.ic_fullscreen_exit,
        R.string.settings_launcher_animation_quality_title to R.drawable.ic_video_settings,
        R.string.settings_launcher_reduced_motion_title to R.drawable.ic_swipe,
        R.string.settings_launcher_background_opacity_title to R.drawable.ic_image_outlined,
        R.string.settings_launcher_text_opacity_title to R.drawable.ic_text_format,
        R.string.settings_launcher_background_video_volume_title to R.drawable.ic_audio_file_filled,
        R.string.settings_title_blur to R.drawable.ic_blur_circular_outlined,
        R.string.settings_launcher_swap_anim_enabled_title to R.drawable.ic_autorenew,
        R.string.settings_launcher_animate_speed_title to R.drawable.ic_speed,
        R.string.settings_launcher_mirror_game_source_title to R.drawable.ic_download,
        R.string.settings_launcher_mirror_addon_platform_source_title to R.drawable.ic_extension_outlined,
        R.string.settings_launcher_log_retention_days_title to R.drawable.ic_auto_delete_outlined,
        R.string.settings_launcher_log_share_title to R.drawable.ic_share_filled,
        R.string.settings_launcher_background_title to R.drawable.ic_image_filled,
        R.string.settings_launcher_font_title to R.drawable.ic_match_case,
        R.string.renderer_config_sfpew_relaxed_context_title to R.drawable.ic_video_settings,
        R.string.settings_control_gesture_control_title to R.drawable.ic_touch_app_outlined,
        R.string.settings_control_gesture_long_press_action_title to R.drawable.ic_touch_app_filled,
        R.string.settings_control_gesture_long_press_delay_title to R.drawable.ic_schedule_outlined,
        R.string.settings_control_gesture_tap_action_title to R.drawable.ic_touch_app_outlined,
        R.string.settings_control_gyroscope_invert_x_title to R.drawable.ic_arrow_left_rounded,
        R.string.settings_control_gyroscope_invert_y_title to R.drawable.ic_arrow_upward,
        R.string.settings_control_gyroscope_sample_rate_title to R.drawable.ic_update,
        R.string.settings_control_gyroscope_sensitivity_title to R.drawable.ic_speed,
        R.string.settings_control_gyroscope_smoothing_title to R.drawable.ic_autorenew,
        R.string.settings_control_gyroscope_smoothing_window_title to R.drawable.ic_filter_alt_outlined,
        R.string.settings_control_gyroscope_title to R.drawable.ic_mobile_rotate_filled,
        R.string.settings_control_mouse_block_touch_title to R.drawable.ic_block_outlined,
        R.string.settings_control_mouse_capture_sensitivity_title to R.drawable.ic_center_focus_strong_outlined,
        R.string.settings_control_mouse_control_mode_title to R.drawable.ic_mouse_filled,
        R.string.settings_control_mouse_enable_click_title to R.drawable.ic_touch_app_filled,
        R.string.settings_control_mouse_hide_title to R.drawable.ic_visibility_off_outlined,
        R.string.settings_control_mouse_long_press_delay_title to R.drawable.ic_schedule_outlined,
        R.string.settings_control_mouse_physical_mouse_mode_title to R.drawable.ic_sports_esports_filled,
        R.string.settings_control_mouse_pointer_arrow_title to R.drawable.ic_arrow_upward,
        R.string.settings_control_mouse_pointer_crosshair_title to R.drawable.ic_center_focus_strong_filled,
        R.string.settings_control_mouse_pointer_ibeam_title to R.drawable.ic_text_format,
        R.string.settings_control_mouse_pointer_link_title to R.drawable.ic_link,
        R.string.settings_control_mouse_pointer_not_allowed_title to R.drawable.ic_block_outlined,
        R.string.settings_control_mouse_pointer_resize_all_title to R.drawable.ic_select_all,
        R.string.settings_control_mouse_pointer_resize_ew_title to R.drawable.ic_arrow_right_rounded,
        R.string.settings_control_mouse_pointer_resize_ns_title to R.drawable.ic_arrow_upward,
        R.string.settings_control_mouse_sensitivity_title to R.drawable.ic_speed,
        R.string.settings_control_mouse_size_title to R.drawable.ic_center_focus_strong_outlined,
        R.string.settings_control_physical_key_bind_ime_title to R.drawable.ic_sports_esports_outlined,
        R.string.settings_game_auto_pick_java_runtime_title to R.drawable.ic_autorenew,
        R.string.settings_game_graphics_api_title to R.drawable.ic_video_settings,
        R.string.settings_game_java_memory_title to R.drawable.ic_dns_outlined,
        R.string.settings_game_java_runtime_title to R.drawable.ic_java,
        R.string.settings_game_jvm_args_title to R.drawable.ic_terminal_outlined,
        R.string.settings_game_log_buffer_flush_interval_title to R.drawable.ic_schedule_outlined,
        R.string.settings_game_log_text_size_title to R.drawable.ic_text_format,
        R.string.settings_game_native_lib_plugin_title to R.drawable.ic_extension_outlined,
        R.string.settings_game_show_log_automatic_title to R.drawable.ic_visibility_outlined,
        R.string.settings_game_skip_game_integrity_check_title to R.drawable.ic_warning_outlined,
        R.string.settings_game_version_custom_info_title to R.drawable.ic_info_outlined,
        R.string.settings_game_version_isolation_title to R.drawable.ic_folder_outlined,
        R.string.settings_gamepad_camera_sensitivity_title to R.drawable.ic_center_focus_strong_filled,
        R.string.settings_gamepad_config_create to R.drawable.ic_add_box_outlined,
        R.string.settings_gamepad_config_delete to R.drawable.ic_delete_outlined,
        R.string.settings_gamepad_config_title to R.drawable.ic_list_alt_check_outlined,
        R.string.settings_gamepad_cursor_sensitivity_title to R.drawable.ic_highlight_mouse_cursor,
        R.string.settings_gamepad_deadzone_title to R.drawable.ic_deselect,
        R.string.settings_gamepad_input_mode_title to R.drawable.ic_touch_app_outlined,
        R.string.settings_gamepad_joystick_mode_title to R.drawable.ic_sports_esports_outlined,
        R.string.settings_gamepad_remapping_reset_title to R.drawable.ic_restart_alt,
        R.string.settings_gamepad_title to R.drawable.ic_videogame_asset_outlined,
        R.string.settings_renderer_full_screen_title to R.drawable.ic_fullscreen_exit,
        R.string.settings_renderer_global_renderer_title to R.drawable.ic_video_settings,
        R.string.settings_renderer_global_vulkan_driver_title to R.drawable.ic_extension_outlined,
        R.string.settings_renderer_max_refresh_rate_title to R.drawable.ic_speed,
        R.string.settings_renderer_resolution_rule_title to R.drawable.ic_center_focus_strong_outlined,
        R.string.settings_renderer_resolution_scale_title to R.drawable.ic_center_focus_strong_filled,
        R.string.settings_renderer_sfpew_plugin_layer_title to R.drawable.ic_package_2_outlined,
        R.string.settings_renderer_shader_dump_title to R.drawable.ic_terminal_outlined,
        R.string.settings_renderer_sustained_performance_title to R.drawable.ic_rocket_launch_filled,
        R.string.settings_renderer_vsync_in_zink_title to R.drawable.ic_autorenew,
        R.string.settings_renderer_vulkan_driver_system_title to R.drawable.ic_android_filled,
        R.string.settings_xoyo_adaptive_performance_title to R.drawable.ic_bolt_filled,
        R.string.settings_xoyo_affinity_policy_title to R.drawable.ic_memory_filled,
    ).map { (text, icon) -> context.getString(text) to icon } }
    val icon = icons.firstOrNull { it.first == title }?.second ?: R.drawable.ic_settings_filled
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier.size(32.dp).background(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                RoundedCornerShape(10.dp),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
        }
        TitleAndSummary(
            modifier = Modifier.weight(1f),
            title = title,
            summary = summary,
            titleStyle = titleStyle,
            summaryStyle = summaryStyle,
        )
    }
}
