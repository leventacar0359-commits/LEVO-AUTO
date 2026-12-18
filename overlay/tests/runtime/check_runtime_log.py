import pathlib,sys
s=pathlib.Path(sys.argv[1]).read_text(errors="replace")
required=("release_launcher_exists", "release_launcher_started", "actual_tv_menu_opens_ayaz",
          "secure_screen_flag_enabled", "actual_webview_present", "embedded_page_native_bridge_ready",
          "turkiye_dunya_home_options", "turkiye_channel_catalog_nonempty", "world_channel_catalog_nonempty",
          "native_hls_playing_and_first_frame_rendered", "native_pause_acknowledged",
          "native_resume_acknowledged", "return_to_fermata_activity_finished", "fermata_launcher_still_active",
          "actual_fermata_navigation_opens_yandex", "native_yandex_controls_present",
          "empty_yandex_search_rejected", "native_yandex_intent_exact_search", "native_yandex_traffic_intent",
          "yandex_https_fallback_intent", "return_from_yandex_to_fermata",
          "actual_fermata_youtube_entry", "native_youtube_controls_present", "youtube_secure_screen_flag",
          "youtube_invalid_url_rejected", "youtube_official_app_search_intent", "youtube_https_fallback_search_intent",
          "youtube_real_webview_present", "youtube_official_iframe_ready", "youtube_actual_video_playback_progress",
          "youtube_player_released_on_return", "return_from_youtube_to_fermata",
          "actual_fermata_radio_entry", "radio_media_session_connected", "radio_turkey_catalog", "radio_world_catalog",
          "radio_search_reference", "radio_station_selection", "radio_real_logo_loaded", "radio_real_live_audio_playing",
          "radio_favorite_saved", "radio_pause", "radio_resume", "radio_return_activity_finished",
          "radio_background_session_retained", "radio_favorite_persisted_after_reentry", "radio_stop_releases_stream",
          "return_from_radio_to_fermata",
          "actual_fermata_music_entry","music_session_connected","music_actual_file_import","music_native_document_picker_requested",
          "music_real_audio_progress","music_embedded_metadata","music_embedded_artwork","music_real_pcm_meter",
          "music_eq_changes_pcm","music_ten_band_controls","music_favorite_saved","music_pause","music_resume",
          "music_return_to_fermata","music_background_session","music_eq_and_favorite_persistence","music_stop",
          "music_external_source_discovered","music_external_browser_children","music_external_metadata_art",
          "music_external_play_protocol","music_external_pause_protocol","music_external_eq_not_misrepresented","return_from_music_to_fermata")
required += ("cockpit_activity_started", "cockpit_gps_and_return_controls_visible",
             "cockpit_location_runtime_permission_granted", "cockpit_returns_to_fermata")
assert "LEVO_RUNTIME_PASS" in s and "LEVO_RUNTIME_FAIL" not in s, "Runtime pass marker missing"
assert "INSTRUMENTATION_CODE: -1" in s, "Android instrumentation did not finish successfully"
assert "INSTRUMENTATION_FAILED" not in s and "shortMsg=" not in s, "Instrumentation failure"
lines={line.strip() for line in s.splitlines()}
for name in required:
    assert name in lines, "Missing runtime test: "+name
print(f"PASS: all {len(required)} mandatory Android runtime checks reported")
