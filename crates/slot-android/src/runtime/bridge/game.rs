//! A game: its launch, its end, the lid, sleep and the hand-over to other apps.
use super::*;

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeExternalReturn(
    _env: *mut c_void, _activity: *mut c_void,
) {
    push(Input::ExternalReturn);
}

/// The Android game slot. handed over is gone (MainAndroidGames).
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeAndroidReturn(
    _env: *mut c_void, _activity: *mut c_void,
) {
    push(Input::AndroidReturn);
}

/// The Android game's last picture, before nativeAndroidReturn: RGBA rows
/// as Android's Bitmap gives them, kept as the B,G,R,X a game's frame is.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeAndroidPicture(
    env: JNIEnv<'_>, _activity: JObject<'_>, rgba: jni::objects::JByteArray<'_>, width: jint, height: jint,
) {
    let picture = android_picture(env.convert_byte_array(&rgba).ok(), width, height);
    *ANDROID_PICTURE.lock().unwrap_or_else(|e| e.into_inner()) = picture;
}

/// RGBA rows to a game frame's B,G,R,X; none when the size doesn't add up.
pub(in crate::runtime) fn android_picture(rgba: Option<Vec<u8>>, width: jint, height: jint)
    -> Option<(Vec<u8>, u32, u32)>
{
    let (width, height) = (u32::try_from(width).ok()?, u32::try_from(height).ok()?);
    if width == 0 || height == 0 || width > 4096 || height > 4096 { return None; }
    let mut pixels = rgba?;
    if pixels.len() != (width * height * 4) as usize { return None; }
    for pixel in pixels.chunks_exact_mut(4) {
        pixel.swap(0, 2);
        pixel[3] = 255;
    }
    Some((pixels, width, height))
}

/// The Android game handed over starts afresh (A or the slot. button held
/// at the insert); read once.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeAndroidFresh(
    _env: *mut c_void, _activity: *mut c_void,
) -> jboolean {
    u8::from(ANDROID_FRESH.swap(false, Ordering::AcqRel))
}

/// Settings > Systems > Android's options (settings::android_options).
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeAndroidOptions(
    _env: *mut c_void, _activity: *mut c_void,
) -> jint {
    ANDROID_OPTIONS.load(Ordering::Acquire)
}

/// Android's version (Build.VERSION.SDK_INT), once at the start.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeSetAndroidSdk(
    _env: *mut c_void, _activity: *mut c_void, sdk: jint,
) {
    ANDROID_SDK.store(u32::try_from(sdk).unwrap_or(0), Ordering::Release);
}

/// What Android says of the slot. button's service and of the Home app,
/// shown on Settings > Systems > Android.
/// `name`: the Home app's when it isn't slot. ("" none chosen).
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeSetAndroidStatus(
    mut env: JNIEnv<'_>, _activity: JObject<'_>, mode: jboolean, home: jboolean, name: JString<'_>,
) {
    ANDROID_STATUS.store(u8::from(mode != 0) | u8::from(home != 0) << 1, Ordering::Release);
    let name = env.get_string(&name).map(|s| s.to_string_lossy().trim().to_owned()).unwrap_or_default();
    let mut shown = ANDROID_HOME_NAME.lock().unwrap_or_else(|e| e.into_inner());
    if *shown != name { *shown = name; }
}

/// An Android page opens over a slot. page that must stay behind it (the
/// ROM folder picker over Library > RomM). A flag, not an Input: onPause's
/// nativeResetInput empties the queue before the renderer could read it.
pub(in crate::runtime) static EXTERNAL_BEGIN: AtomicBool = AtomicBool::new(false);

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeExternalBegin(
    _env: *mut c_void, _activity: *mut c_void,
) {
    EXTERNAL_BEGIN.store(true, Ordering::Release);
}

/// A ROM, BIOS or slot. folder was chosen from Library.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeExternalClose(
    _env: *mut c_void, _activity: *mut c_void,
) {
    push(Input::ExternalClose);
}

/// Set only after Android's destination-core Save State dialogue has been
/// answered, and consume exactly once at the matching ROM load.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeSetNextResumeMode(
    _env: *mut c_void, _this: *mut c_void, mode: jint,
) {
    NEXT_RESUME_MODE.store(if matches!(mode, -1..=1) {mode} else {-1},
        Ordering::Release);
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativePollSaveFlush(
    env: JNIEnv<'_>, _this: JObject<'_>,
) -> jni::sys::jstring {
    let item=SAVE_SYNC.lock().unwrap_or_else(|e|e.into_inner()).pop_front();
    match item.and_then(|s|env.new_string(s).ok()) {
        Some(s)=>s.into_raw(),
        None=>std::ptr::null_mut(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativePollCartSfx(
    _env: *mut c_void, _this: *mut c_void,
) -> jint {
    CART_SFX.lock().unwrap_or_else(|e| e.into_inner()).pop_front().unwrap_or(0)
}

/// A cart Splore saved to the ROM folder (Pico8Favourites): it came from the
/// player's own PICO-8, so it plays there, unless that is the default already.
/// Its file name, as the library will name the game (library::game_keys).
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativePlayOnPico8(
    mut env: JNIEnv<'_>, _this: JObject<'_>, filename: JString<'_>,
) {
    let Ok(name) = env.get_string(&filename) else { return };
    let name = name.to_string_lossy().trim().to_lowercase();
    if name.is_empty() || name.contains('/') { return; }
    let paths = PATHS.lock().unwrap_or_else(|e| e.into_inner()).clone();
    let Some((storage, _)) = paths else { return };
    let key = core_selection::key_of_name(&format!("pico8/{name}"));
    if let Err(error) = slot_store::choose_core(&storage, &key, Platform::Pico8, Core::Pico8) {
        crate::log_warn(&format!("Splore favourite's core not saved: {error}"));
    }
}

/// A launch request waits for Android (3.2 perf): asked by the GL thread
/// after each frame, so the request is taken at once instead of at the
/// next 100 ms pulse. Nothing is taken here.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeLaunchWaiting(
    _env: JNIEnv<'_>, _this: JObject<'_>,
) -> jni::sys::jboolean {
    let waiting = REQUEST.lock().unwrap_or_else(|e| e.into_inner()).is_some();
    if waiting { jni::sys::JNI_TRUE } else { jni::sys::JNI_FALSE }
}

/// Whether the launch of [uri] waits: for its own eject's state still being
/// written ([writing]: that cart, None when unknown), or for its save's
/// copy still queued (SAVE_SYNC events, {"uri": …}).
fn launch_waits(uri: &str, pending: bool, writing: Option<&str>, queued: &[String]) -> bool {
    let theirs = |event: &String| serde_json::from_str::<serde_json::Value>(event).ok()
        .and_then(|v| v.get("uri").and_then(|u| u.as_str()).map(|u| u == uri))
        .unwrap_or(true);
    (pending && writing.is_none_or(|w| w == uri)) || queued.iter().any(theirs)
}

#[cfg(test)]
mod android_picture_tests {
    use super::android_picture;

    #[test]
    fn android_pictures_become_game_frames() {
        // Android's red, green: the game frame's B,G,R,X.
        let rgba = vec![255, 0, 0, 7, 0, 255, 0, 0];
        assert_eq!(android_picture(Some(rgba), 2, 1), Some((vec![0, 0, 255, 255, 0, 255, 0, 255], 2, 1)));
        // A size that doesn't add up, or none: no picture, a black screen.
        assert_eq!(android_picture(Some(vec![0; 8]), 3, 1), None);
        assert_eq!(android_picture(Some(vec![0; 8]), -2, -1), None);
        assert_eq!(android_picture(None, 2, 1), None);
    }
}

#[cfg(test)]
mod launch_wait_tests {
    use super::launch_waits;

    #[test]
    fn only_the_same_cart_waits_for_its_eject() {
        let event = |uri: &str| serde_json::json!({"uri": uri, "core": "pico8"}).to_string();
        // PICO-8's big state still being written: PICO-8 waits, a Neo Geo game doesn't.
        assert!(launch_waits("content://pico", true, Some("content://pico"), &[]));
        assert!(!launch_waits("content://neo", true, Some("content://pico"), &[]));
        // A write for an unknown cart: everyone waits, as before.
        assert!(launch_waits("content://neo", true, None, &[]));
        // Its save's copy still queued: the same cart waits, another doesn't.
        assert!(launch_waits("content://pico", false, None, &[event("content://pico")]));
        assert!(!launch_waits("content://neo", false, None, &[event("content://pico")]));
        // An event that can't be read: wait, as before.
        assert!(launch_waits("content://neo", false, None, &["?".into()]));
        assert!(!launch_waits("content://neo", false, None, &[]));
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativePollLaunchUri(
    env: JNIEnv<'_>, _this: JObject<'_>,
) -> jstring {
    // The last eject's state is still being written: its save is copied on
    // first (SAVE_SYNC), then a launch of that cart reads it whole. Another
    // cart starts at once (3.4.0-beta7: after PICO-8's 33 MB state, a Neo
    // Geo game waited up to 1.3 s).
    let mut request = REQUEST.lock().unwrap_or_else(|e| e.into_inner());
    let Some(uri) = request.as_deref() else { return std::ptr::null_mut() };
    let writing = STATE_WRITTEN_FOR.lock().unwrap_or_else(|e| e.into_inner()).clone();
    let queued: Vec<String> = SAVE_SYNC.lock().unwrap_or_else(|e| e.into_inner()).iter().cloned().collect();
    if launch_waits(uri, crate::game::state_writes_pending(), writing.as_deref(), &queued) {
        return std::ptr::null_mut();
    }
    let next = request.take();
    drop(request);
    if next.is_some() { crate::frame_watch::handed(); }
    match next.and_then(|v| env.new_string(v).ok()) {
        Some(v) => v.into_raw(), None => std::ptr::null_mut(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeGameReady(
    mut env: JNIEnv<'_>, _this: JObject<'_>, uri: JString<'_>, path: JString<'_>,
) {
    if let (Ok(uri), Ok(path)) = (env.get_string(&uri), env.get_string(&path)) {
        push(Input::GameReady {
            uri: uri.to_string_lossy().into_owned(),
            path: path.to_string_lossy().into_owned(),
        });
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeGameError(
    mut env: JNIEnv<'_>, _this: JObject<'_>, uri: JString<'_>, message: JString<'_>,
) {
    if let (Ok(uri), Ok(message)) = (env.get_string(&uri), env.get_string(&message)) {
        push(Input::GameError {
            uri: uri.to_string_lossy().into_owned(),
            message: message.to_string_lossy().into_owned(),
        });
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeExitGame(
    _env: *mut c_void, _this: *mut c_void,
) { push(Input::Exit); }

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeGetVideoMode(
    _env: *mut c_void, _this: *mut c_void,
) -> jint {
    i32::from(ACTIVE_VIDEO_MODE.load(Ordering::Acquire))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeSetVideoMode(
    _env: *mut c_void, _this: *mut c_void, mode: jint,
) {
    let m = mode.clamp(0, 2) as u8;
    ACTIVE_VIDEO_MODE.store(m, Ordering::Release);
    push(Input::SetVideoMode(m));
}

fn build_active_cheats_json() -> String {
    let ctx = ACTIVE_CHEATS.lock().unwrap_or_else(|e| e.into_inner()).clone();
    match ctx {
        Some(ctx) if ctx.takes_cheats => {
            let has_pack = matches!(
                ctx.platform,
                Platform::Gb | Platform::Gbc | Platform::Gba | Platform::Nes | Platform::Snes
                    | Platform::Md | Platform::Sms | Platform::Gg | Platform::Ws | Platform::Pce
            );
            let checksums = if has_pack {
                std::fs::read(&ctx.rom_path)
                    .map(|rom| crate::cheats::rom_checksums(ctx.platform, &rom))
                    .unwrap_or_default()
            } else {
                Vec::new()
            };
            let mut sources = crate::cheats::lookup(ctx.platform, &checksums, &ctx.rom_stem);
            if let Some(opt) = ctx.option_cheats {
                sources.insert(0, opt);
            }
            let storage = PATHS.lock().unwrap_or_else(|e| e.into_inner())
                .as_ref().map(|(root, _)| root.clone());
            if let Some(storage) = storage {
                if let Some(Ok(custom)) = crate::cheats::custom(&storage, ctx.platform, &ctx.rom_stem, &ctx.title) {
                    sources.insert(0, custom);
                }
            }
            let json_sources: Vec<serde_json::Value> = sources.into_iter().map(|src| {
                let cheats: Vec<serde_json::Value> = src.cheats.into_iter().map(|c| {
                    let on = ctx.active.iter().any(|a| a.code == c.code);
                    serde_json::json!({ "desc": c.desc, "code": c.code, "on": on })
                }).collect();
                serde_json::json!({ "label": src.label, "cheats": cheats })
            }).collect();
            serde_json::json!({ "supported": true, "sources": json_sources }).to_string()
        }
        _ => serde_json::json!({ "supported": false, "sources": [] }).to_string(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeActiveCheatCount(
    _env: *mut c_void, _this: *mut c_void,
) -> jint {
    ACTIVE_CHEATS.lock().unwrap_or_else(|e| e.into_inner())
        .as_ref()
        .map_or(0, |ctx| ctx.active.len() as jint)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeListCheatsJson(
    env: JNIEnv<'_>, _this: JObject<'_>,
) -> jstring {
    let payload = build_active_cheats_json();
    env.new_string(payload).map_or(std::ptr::null_mut(), |s| s.into_raw())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeRefreshCheatsJson(
    env: JNIEnv<'_>, _this: JObject<'_>,
) -> jstring {
    let ctx = ACTIVE_CHEATS.lock().unwrap_or_else(|e| e.into_inner()).clone();
    let storage = PATHS.lock().unwrap_or_else(|e| e.into_inner())
        .as_ref().map(|(root, _)| root.clone());
    if let (Some(ctx), Some(storage)) = (ctx, storage) {
        if matches!(ctx.platform, Platform::NeoGeo | Platform::Arcade) {
            let bios = storage.join("BIOS");
            crate::cheats::clear_fbneo_none_markers(&bios, Some(&ctx.rom_stem));
            let _ = crate::cheats::stage_fbneo(&bios, &ctx.rom_stem);
        }
    }
    let payload = build_active_cheats_json();
    env.new_string(payload).map_or(std::ptr::null_mut(), |s| s.into_raw())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeScanLibraryCheats(
    env: JNIEnv<'_>, _this: JObject<'_>,
) -> jstring {
    let storage = PATHS.lock().unwrap_or_else(|e| e.into_inner())
        .as_ref().map(|(root, _)| root.clone());
    let entries = LIBRARY.lock().unwrap_or_else(|e| e.into_inner()).entries.clone();
    let result = match (storage, entries) {
        (Some(storage), Some(entries)) => {
            let (matched, total) = crate::cheats::scan_library_cheat_count(&storage, &entries);
            format!("{matched}/{total}")
        }
        _ => "0/0".to_string(),
    };
    env.new_string(result).map_or(std::ptr::null_mut(), |s| s.into_raw())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeMissingCheatsJson(
    env: JNIEnv<'_>, _this: JObject<'_>,
) -> jstring {
    let storage = PATHS.lock().unwrap_or_else(|e| e.into_inner())
        .as_ref().map(|(root, _)| root.clone());
    let entries = LIBRARY.lock().unwrap_or_else(|e| e.into_inner()).entries.clone();
    let payload = match (storage, entries) {
        (Some(storage), Some(entries)) => {
            let items: Vec<serde_json::Value> = crate::cheats::missing_library_cheats(&storage, &entries)
                .into_iter()
                .map(|(p, stem, set)| serde_json::json!({ "p": p, "stem": stem, "set": set }))
                .collect();
            serde_json::Value::Array(items).to_string()
        }
        _ => "[]".to_string(),
    };
    env.new_string(payload).map_or(std::ptr::null_mut(), |s| s.into_raw())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeTakeUnlistedGame(
    env: JNIEnv<'_>, _this: JObject<'_>,
) -> jstring {
    let next = UNLIST_GAME.lock().unwrap_or_else(|e| e.into_inner()).take();
    match next.and_then(|v| env.new_string(v).ok()) {
        Some(v) => v.into_raw(),
        None => std::ptr::null_mut(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeToggleCheat(
    mut env: JNIEnv<'_>, _this: JObject<'_>, desc: JString<'_>, code: JString<'_>,
) -> jboolean {
    let (Ok(desc), Ok(code)) = (env.get_string(&desc), env.get_string(&code)) else {
        return 0;
    };
    let desc = desc.to_string_lossy().into_owned();
    let code = code.to_string_lossy().into_owned();
    let mut guard = ACTIVE_CHEATS.lock().unwrap_or_else(|e| e.into_inner());
    let Some(ctx) = guard.as_mut() else { return 0 };
    if !ctx.takes_cheats { return 0; }
    let now_on = if let Some(pos) = ctx.active.iter().position(|c| c.code == code) {
        ctx.active.remove(pos);
        false
    } else {
        if let Some(key) = crate::cheats::option_key(&code) {
            ctx.active.retain(|c| crate::cheats::option_key(&c.code) != Some(key));
        }
        ctx.active.push(crate::cheats::Cheat { desc, code });
        true
    };
    let next = ctx.active.clone();
    drop(guard);
    push(Input::SetCheats(next));
    u8::from(now_on)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeClearCheats(
    _env: *mut c_void, _this: *mut c_void,
) {
    let mut guard = ACTIVE_CHEATS.lock().unwrap_or_else(|e| e.into_inner());
    if let Some(ctx) = guard.as_mut() {
        ctx.active.clear();
        drop(guard);
        push(Input::SetCheats(Vec::new()));
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeLaunchDirect(
    mut env: JNIEnv<'_>, _this: JObject<'_>, uri: JString<'_>, fresh: jboolean,
) {
    if let Ok(uri) = env.get_string(&uri) {
        push(Input::DirectLaunch {
            uri: uri.to_string_lossy().into_owned(),
            fresh: fresh != 0,
        });
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeLidCover(
    _env: *mut c_void, _this: *mut c_void, closed: jboolean,
) { push(Input::LidCover(closed != 0, false)); }

/// The lid with no cover animation: the RG Rotate opened out of sleep.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeLidCoverNow(
    _env: *mut c_void, _this: *mut c_void, closed: jboolean,
) { push(Input::LidCover(closed != 0, true)); }

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeRotateSleepState(
    _env: *mut c_void, _this: *mut c_void, state: jint,
) { ROTATE_SLEEP_STATE.store(state.clamp(0, 2) as u8, Ordering::Release); }

/// Settings > Interface > RG Rotate: [dim after s, sleep after s (0 never),
/// black cover with no game, animations].
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeRotateDelays<'a>(
    env: JNIEnv<'a>, _this: JObject<'a>,
) -> jni::sys::jintArray {
    let packed = ROTATE_DELAYS.load(Ordering::Acquire);
    let values = [((packed >> 16) & 0x3fff) as i32, (packed & 0xffff) as i32,
        ((packed >> 30) & 1) as i32, ((packed >> 31) & 1) as i32];
    match env.new_int_array(4) {
        Ok(array) => {
            let _ = env.set_int_array_region(&array, 0, &values);
            array.into_raw()
        }
        Err(_) => std::ptr::null_mut(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeLidStep(
    _env: *mut c_void, _this: *mut c_void,
) { push(Input::LidStep); }

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeIsPlaying(
    _env: *mut c_void, _this: *mut c_void,
) -> jboolean { PLAYING.load(Ordering::Acquire) as jboolean }

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeGameUnpaused(
    _env: *mut c_void, _this: *mut c_void,
) -> jboolean { GAME_UNPAUSED.load(Ordering::Acquire) as jboolean }

/// The player answered a window before the game, after `ms` (beta39): the
/// insertion's line leaves it out.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_ef50_ko_MainActivity_nativeLaunchAsked(
    _env: *mut c_void, _this: *mut c_void, ms: i64,
) {
    crate::frame_watch::asked(ms.max(0) as u128);
}
