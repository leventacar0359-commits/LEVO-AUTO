#!/usr/bin/env bash
set -uo pipefail

mkdir -p diagnostics test-bin/jvm
failures=0

run_test() {
  local name="$1"
  shift
  if "$@" >"diagnostics/${name}.log" 2>&1; then
    printf 'PASS %s\n' "$name"
  else
    local status=$?
    printf 'FAIL %s (exit %s; see diagnostics/%s.log)\n' "$name" "$status" "$name"
    failures=$((failures + 1))
  fi
}

run_yandex_tests() {
  local output="test-bin/jvm/yandex"
  mkdir -p "$output" &&
    javac -d "$output" overlay/navigation/YandexLinks.java overlay/navigation/TestYandexLinks.java &&
    java -cp "$output" me.aap.fermata.levo.navigation.TestYandexLinks
}

run_youtube_link_tests() {
  local output="test-bin/jvm/youtube"
  mkdir -p "$output" &&
    javac -d "$output" overlay/youtube/YouTubeLinks.java overlay/youtube/TestYouTubeLinks.java &&
    java -cp "$output" me.aap.fermata.levo.youtube.TestYouTubeLinks
}

run_radio_tests() {
  local output="test-bin/jvm/radio"
  mkdir -p "$output" &&
    javac -d "$output" overlay/radio/RadioStation.java overlay/radio/TestRadioStation.java &&
    java -cp "$output" me.aap.fermata.levo.radio.TestRadioStation
}

run_music_tests() {
  local output="test-bin/jvm/music"
  mkdir -p "$output" &&
    javac -d "$output" overlay/music/EqProfile.java overlay/music/EqEngine.java overlay/music/TestEqEngine.java &&
    java -cp "$output" me.aap.fermata.levo.music.TestEqEngine
}

if python3 overlay/tests/prepare_test_fixtures.py >diagnostics/test_fixtures.log 2>&1; then
  printf 'PASS test_fixtures\n'
else
  status=$?
  printf 'FAIL test_fixtures (exit %s; see diagnostics/test_fixtures.log)\n' "$status"
  failures=$((failures + 1))
fi

run_test ayaz_html python3 overlay/tests/check_html.py overlay/generated/AyazEda-TV.html
run_test ayaz_logic node overlay/ayaz/test_logic.cjs overlay/generated/AyazEda-TV.html --fixture
run_test java_syntax java overlay/ayaz/ParseJava.java overlay/ayaz/AyazActivity.java overlay/ayaz/AyazEntry.java overlay/tests/runtime/*.java overlay/navigation/*.java overlay/youtube/*.java overlay/radio/*.java overlay/music/*.java
run_test yandex run_yandex_tests
run_test youtube_links run_youtube_link_tests
run_test youtube_player node overlay/youtube/test_player.cjs overlay/youtube/player.html
run_test radio_model run_radio_tests
run_test radio_catalog python3 overlay/radio/test_catalog.py
run_test music_dsp run_music_tests
run_test patch_fixtures python3 overlay/tests/test_patch.py

if (( failures )); then
  printf '%s local test group(s) failed; see diagnostics/*.log\n' "$failures" >&2
  exit 1
fi
printf 'All local test groups passed.\n'
