# Chapter: Google Play release readiness

Phase 1 audit, read only. Audited commit `75f3a0a` (main, 2026-12-01) on 2026-12-09.

| | |
|---|---|
| Store title (working) | Chapter |
| Package | `com.audio.nplayer` (release), `com.audio.nplayer.debug` (debug) |
| Module | `:app`, plus 8 `:core:*`, 5 `:feature:*` and `:widget` libraries |
| SDK levels | minSdk 26, targetSdk 36, compileSdk 37 (`gradle/libs.versions.toml:4-6`) |
| Current version | `0.16.0-m16`, versionCode `1000 + CI run number` on CI (last: 1046), 18 locally |
| CI | GitHub Actions, `.github/workflows/ci.yml` |
| Build environment | No Android SDK in the audit environment. Evidence comes from source, the CI-built APK of run 46 (`0.16.0-m16.46`, debug variant) and its decoded manifest. |

Status key: PASS = meets the requirement now. FIX = code or config change needed. OWNER ACTION = only the owner can do or decide it. N/A = does not apply.

## Verdict

**Not ready.** The code base is in good shape for Play (target 36, edge-to-edge, predictive back, 16 KB aligned native libs, no ads, analytics or tracking SDKs, explicit `exported` everywhere). What is missing is the release plumbing and the paperwork around it.

Blockers, in the order to clear them:

1. **Release is signed with the debug key** (`app/build.gradle.kts:33`). Needs an upload key and a CI signing config that fails without it.
2. **No `.aab` is built.** CI runs `assembleRelease` only (`ci.yml:90`). Needs `bundleRelease` on tag or manual run, with `mapping.txt` kept.
3. **versionCode source is fragile.** It is `1000 + github.run_number`, which restarts if the workflow is renamed or recreated, and a local build gives 18. Needs one documented, monotonic source.
4. **No privacy policy URL**, and Settings > About > Privacy is a text row with no link (`SettingsScreen.kt:418`).
5. **Home-server tokens go into Google cloud backup.** `remote_server.token` and `refresh_token` live in the Room DB (`RemoteServerEntity.kt:29-30`), and the whole DB is included in `cloud-backup` and `device-transfer` (`data_extraction_rules.xml:12,17`).
6. **Owner-side Play setup** (developer account, identity verification, closed test with 12+ testers for 14 days if the account is personal and new, Console declarations including two foreground service videos). See the OWNER ACTION list.

Not blockers but should be fixed before production: dataSync foreground service started without a user action, plain-HTTP default for server addresses, `RECORD_AUDIO` justification, foldable screenshots needed from April 2027.

## Audit table

| Area | Requirement | Current state (evidence) | Status | Fix |
|---|---|---|---|---|
| A. Signing | Play App Signing; uploads signed with a separate upload key | Release uses `signingConfigs.getByName("debug")` (`app/build.gradle.kts:33`, comment says "replace before publishing") | FIX | Add `release` signingConfig reading path/alias/passwords from env vars or git-ignored `keystore.properties`; fail the release task if missing |
| A. Signing | Upload keystore exists, backed up in two places | Not in repo (correct). No record that one exists | OWNER ACTION | Generate RSA 4096, 25+ years, store outside repo, back up .jks + both passwords in password manager and offline |
| A. Signing | CI decodes keystore from a base64 secret, never falls back to debug | No signing secrets or step in `ci.yml` | FIX | Add secrets `UPLOAD_KEYSTORE_B64`, `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_ALIAS`, `UPLOAD_KEY_PASSWORD`; decode in the release job only |
| A. Signing | `.gitignore` covers keys and service accounts | `*.jks`, `*.keystore`, `keystore.properties` covered (`.gitignore`). `service-account*.json` not covered | FIX | Add `service-account*.json` and `*.p12` |
| A. Signing | Committed secrets | None found (`git ls-files` scan for jks/keystore/json/token; only Room schema JSON) | PASS | |
| A. Signing | Choose Google-generated app signing key at first upload | Not yet uploaded | OWNER ACTION | Accept Google-generated key. No Sign-In/Firebase/Maps, so no SHA registration needed |
| B. Versioning | versionCode strictly increasing, never reused | `1000 + ciBuildNumber`, else 18 (`app/build.gradle.kts:15`). `run_number` resets if the workflow file is renamed or re-created; a local release build would be 18 | FIX | Release versionCode from the tag (for example `v1.0.0` gives 10000) or from a committed `version.properties`, with a CI check that it is higher than the last one |
| B. Versioning | versionName human-readable, matches notes and tag | `0.16.0-m16` plus `.run` on CI (`app/build.gradle.kts:16`); milestone suffix is internal | FIX | Use plain semver for Play (`1.0.0`); keep `-m` builds for Obtainium |
| B. Versioning | Debug/Obtainium builds do not collide with Play | Debug uses `.debug` suffix (`app/build.gradle.kts:26`), separate package | PASS | |
| C. Bundle | Build `.aab` with `:app:bundleRelease` | Not built anywhere | FIX | Add release job: trigger on `v*` tag and `workflow_dispatch` only |
| C. Bundle | Minify and shrink resources, not debuggable | `optimization { enable = true }` (AGP 9 DSL, `app/build.gradle.kts:29`); release not debuggable by default | PASS (verify) | Confirm `mapping.txt` and shrunk resources in the first release build output |
| C. Bundle | Keep rules for reflection/serialisation | Only template comments in `app/src/main/keepRules/rules.keep`. Hilt, Room, WorkManager, kotlinx.serialization ship consumer rules. One reflective call on framework `HttpURLConnection.method` (`Http.kt:73`), not affected by R8 | PASS (verify) | Smoke-test the minified release build on a device; CI only runs instrumented tests on debug |
| C. Bundle | Archive `mapping.txt` and native symbols, upload to Play | Not archived | FIX | Attach `mapping.txt` to the GitHub release; native libs are AndroidX prebuilts, no symbols to upload |
| C. Bundle | Check bundle with bundletool / APK Analyzer | Not done | FIX | Add a `bundletool build-apks` + size report step to the release job |
| C. Bundle | No release build on every push | Main pushes build debug + `assembleRelease` for checks only, publish debug APK for Obtainium | PASS | Keep; add the separate tag-triggered release job |
| D. Target SDK | New apps and updates target API 36 since 31 Aug 2026 | `targetSdk = "36"`, `compileSdk = "37"` (`libs.versions.toml:4-5`) | PASS | Plan API 37 before Aug 2027 (announced) |
| D. Target SDK | minSdk chosen on purpose | 26 (Android 8.0) | PASS | Note reach in store listing plan |
| D. Edge-to-edge | Draw behind system bars, apply insets | `enableEdgeToEdge()` (`MainActivity.kt:35`) | PASS | |
| D. Predictive back | OnBackInvokedCallback / BackHandler | `android:enableOnBackInvokedCallback="true"` (`app/src/main/AndroidManifest.xml`), Compose navigation | PASS | |
| D. Large screens | Works in landscape, split screen, resized; no orientation lock | `resizeableActivity="true"`, no `screenOrientation`, two-pane at >= 840 x 480 dp (build log M6), `configChanges` handles rotation without recreation | PASS (verify) | Test fold/unfold and process death on a foldable emulator; April 2027 "adaptive ready" baseline applies |
| D. State | Keep state over config change and process death | 72 uses of `rememberSaveable`/`SavedStateHandle`/`BackHandler`; playback state lives in the service | PASS (verify) | Add a "Don't keep activities" pass to the manual test plan |
| D. Notifications | POST_NOTIFICATIONS asked in context | Onboarding asks with a rationale (`OnboardingScreen.kt:136-153`) | PASS | |
| D. Media access | Partial media access / photo picker | `READ_MEDIA_AUDIO` only for "Scan device storage"; folders use SAF; no images/video | PASS | |
| D. FGS types | Each foreground service declares a type | `mediaPlayback` (PlaybackService), `dataSync` (WorkManager scan) in merged manifest | PASS | See E for Console declarations |
| D. Exact alarms | Avoid exact alarms | None declared | N/A | |
| D. 16 KB pages | Native libs 16 KB aligned | 2 AndroidX `.so` files per ABI; all `LOAD` segments `0x4000` (readelf on run 46 APK); CI checks with `scripts/check-16kb-alignment.sh` | PASS | |
| D. Debug leftovers | No StrictMode, debuggable, test endpoints in release | StrictMode only `if (BuildConfig.DEBUG)` (`ChapterApplication.kt:38`) | PASS | |
| D. Debug leftovers | No logs of user data | 3 `Log.w` calls; `LibraryScanEngine.kt:130` logs a book folder name on scan failure | PASS (minor) | Optional: drop the name from the log |
| D. Cleartext | HTTPS only unless justified | `cleartextTrafficPermitted="true"` and user CAs trusted app-wide (`network_security_config.xml:7-10`) for LAN Jellyfin/Audiobookshelf. Open Library is HTTPS. `normalizeBaseUrl` defaults to `http://` (`Http.kt:83`) | FIX (soft) | Keep cleartext for LAN servers but default to `https://` when no scheme is typed, and warn before sending a password over HTTP to a non-private address |
| D. Exported | Every component with an intent filter sets `exported` | All app and library components explicit in merged manifest | PASS | |
| D. Backups | dataExtractionRules and fullBackupContent set on purpose, tokens excluded | Both set (`data_extraction_rules.xml`, `backup_rules.xml`) but include the DB, which holds server tokens | FIX | Move tokens out of the backed-up DB (EncryptedFile/Keystore-backed store excluded from backup), or exclude a separate credentials DB |
| E. Permissions | Every permission justified | See merged manifest list below; all used | PASS | |
| E. Permissions | `RECORD_AUDIO` core and explained | Only for "Text" (live transcript); runtime request when user turns Text on (`TranscriptPanel.kt:94-97`); recogniser is on-device (`OnDeviceRecognizer.kt:59,117`); audio comes from the book file, mic never opened | OWNER ACTION | Confirm it is needed on Android 13+ with `EXTRA_AUDIO_SOURCE`; if yes, keep and explain in the policy and listing |
| E. Permissions | Foreground service declarations in Console | `mediaPlayback` and `dataSync` both need App content declarations with a video | OWNER ACTION | Record two videos: user presses Play; user taps "Scan now" |
| E. Permissions | dataSync used only for user-started work | Scan also runs at app start ("Rescan when the app opens") and from folder watch; `tryForeground` promotes when possible (`LibraryScanWorker.kt:64-71`) | FIX | Only call `setForeground` for scans the user started; let automatic scans run as normal background work |
| E. Permissions | Advertising ID only if used | No `AD_ID` permission, no Play services or ad SDKs | PASS | Console answer: No |
| E. Permissions | Restricted permissions (SMS, call log, all files, QUERY_ALL_PACKAGES, background location, accessibility) | None. `<queries>` limited to `RecognitionService` | N/A | |
| F. Privacy policy | Public, non-geofenced web page naming developer and email | None | FIX + OWNER ACTION | Draft `docs/privacy.md` from code; host on `nikhil914.github.io`; owner supplies developer name and support email |
| F. Privacy policy | Linked inside the app | Settings > About > Privacy shows a summary only, no link (`SettingsScreen.kt:418`) | FIX | Make the row open the policy URL |
| F. Data safety | Form drafted, matches policy and behaviour | Not drafted | FIX | Draft `docs/release/DATA_SAFETY.md` |
| F. Data safety | "No data collected" only if true | App sends data only to (a) the home server the user signs in to (credentials, progress), (b) Open Library when the user taps Look up (title, author). No developer backend, no SDK collection | OWNER ACTION | Recommended: "No data collected", with both flows explained in the policy as user-initiated transfers to services the user chooses. Owner confirms |
| F. Disclosure | Prominent disclosure before unexpected collection | Nothing unexpected is collected | N/A | |
| F. Account deletion | Required if users can create accounts in the app | No app accounts. Users sign in to their own servers and can sign out (`servers_remove`) | N/A | Say so in Console |
| F. AI features | Disclose third-party AI processing | Transcript uses the on-device system recogniser, no third-party model | N/A | |
| G. Content rating | IARC questionnaire | Not done | OWNER ACTION | Answers drafted in `CONSOLE_ANSWERS.md` (Phase 2) |
| G. Audience | Target audience set; not aimed at children | No child-directed content; icon is abstract | OWNER ACTION | Recommend 13+ or 18+ |
| G. Content policies | UGC, gambling, health, finance, impersonation, IP | None of these features. Design follows Samsung Music's feel; no Samsung names or assets found in strings | PASS | Owner: check that "Chapter" does not clash with an existing Play listing or trademark |
| G. Monetisation | Play Billing / ads policy | Free, no billing, no ads | N/A | |
| G. Console answers | All App content items drafted | Not drafted | FIX | `docs/release/CONSOLE_ANSWERS.md` |
| G. Developer verification | Identity verified; package registered | Play-only apps are registered automatically; identity check in Console | OWNER ACTION | Also register the debug signing key if Obtainium sideloading must keep working once enforcement reaches the owner's region (2027) |
| H. Vitals | Crash < 1.09%, ANR < 0.47% | No crash reporter (correct: none disclosed). Application.onCreate launches work off main thread (`ChapterApplication.kt:42-53`); StrictMode clean in debug per build log | PASS (monitor) | Rely on Android vitals + pre-launch report |
| H. ANR | No disk/network on main thread | `Http` runs on `Dispatchers.IO` (`Http.kt:26,49`); `getPackageInfo` in composition (`SettingsScreen.kt:413`) is a small binder call | PASS | |
| H. Tests | Release lint, unit and UI tests | CI runs `lintDebug` and unit tests; `checkReleaseBuilds = true` runs lint vital on `assembleRelease`; instrumented tests on API 34 emulator | PASS (partial) | Add `lintRelease` in the release job |
| H. Device matrix | Release build on minSdk, target, foldable, 16 KB, low RAM, dark, 200% font, RTL/other language, TalkBack | Debug instrumented tests on API 34 only. Build log M9 covers 200% font, RTL | OWNER ACTION | Manual pass on internal track build |
| H. Accessibility | Labels, 48dp targets, contrast, scaling | Contrast checks at runtime (`Theme.kt:96`), M9 a11y work | PASS (verify) | Pre-launch report will confirm |
| H. Launcher | Adaptive icon with monochrome; splash | `ic_launcher.xml` has background, foreground, monochrome; system splash held until settings load (`MainViewModel.kt:18`) | PASS | |
| H. Baseline profile | Cold start | Hand-written `app/src/main/baseline-prof.txt` | PASS | |
| I. Listing | Title <= 30, short <= 80, full <= 4000 | Not drafted | FIX | `docs/release/STORE_LISTING.md` |
| I. Assets | 512 icon, 1024x500 feature graphic, 2-8 phone screenshots, tablet and (from April 2027) 3 foldable screenshots | None | OWNER ACTION | Capture from release build; I can produce the icon PNG from the vector |
| J. Notes | Per-release notes <= 500 chars, CHANGELOG, tag | GitHub releases carry commit subjects only | FIX | `docs/release/notes/1.0.0.txt`, `CHANGELOG.md`, tag `v1.0.0` |
| K. Testing | Internal test first; closed test 12 testers x 14 days for new personal accounts | Not started | OWNER ACTION | Recruit 15-20 testers |
| L. Rollout | Staged rollout and halt rule | Not documented | FIX | `docs/release/RELEASING.md` |
| M. Post-launch | Monitoring checklist, yearly target SDK | Not documented | FIX | In `RELEASING.md` |

## Merged release manifest

Taken from the run 46 APK (debug variant). The release manifest is the same minus `debuggable="true"`, the `.debug` suffix and the debug-only `androidx.compose.ui.tooling.PreviewActivity` and `androidx.activity.ComponentActivity` test activities.

| Permission | Added by | Why |
|---|---|---|
| `POST_NOTIFICATIONS` | `:app` | Playback and scan notifications (Android 13+) |
| `INTERNET` | `:core:remote` | Home servers, Open Library lookup |
| `ACCESS_NETWORK_STATE` | `:core:remote` | Sync only when online |
| `FOREGROUND_SERVICE` | `:core:media`, `:core:scanner` | Playback service, long scans |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | `:core:media` | PlaybackService |
| `FOREGROUND_SERVICE_DATA_SYNC` | `:core:scanner` | WorkManager scan notification |
| `WAKE_LOCK` | `:core:media` (and WorkManager) | Playback with screen off |
| `RECORD_AUDIO` | `:core:transcript` | On-device speech recogniser for "Text" |
| `READ_MEDIA_AUDIO` | `:core:scanner` | "Scan device storage" via MediaStore |
| `READ_EXTERNAL_STORAGE` (maxSdk 32) | `:core:scanner` | Same, Android 12 and lower |
| `RECEIVE_BOOT_COMPLETED` | WorkManager | Reschedule periodic sync and backup |
| `com.audio.nplayer.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | androidx.core | Signature-level, internal |

Exported components: `MainActivity` (launcher, `MEDIA_PLAY_FROM_SEARCH`), `PlaybackService` (Media3 browse, required for Auto/Wear/system UI), `MediaButtonReceiver`, `NowPlayingWidgetReceiver`, `SleepTimerTileService` (`BIND_QUICK_SETTINGS_TILE`), plus library components guarded by system permissions (`SystemJobService`, `DiagnosticsReceiver`, `ProfileInstallReceiver`, `GlanceRemoteViewsService`, Media3 `BluetoothValidationActivity`).

## Release dependencies

All from `gradle/libs.versions.toml`. No ads, analytics, crash reporting, Firebase or Play services.

| Dependency | Version | Data collection |
|---|---|---|
| AndroidX core, activity, lifecycle, navigation, Compose BOM, material3, adaptive | 1.19.1 / 1.13.0 / 2.11.0 / 2.10.2 / 2026.09.00 | None |
| Room, DataStore, WorkManager, Glance, Palette, profileinstaller | 2.8.5 / 1.2.1 / 2.12.0 / 1.2.0 / 1.0.0 | None (on device) |
| Media3 exoplayer, session, inspector, ui-compose | 1.11.1 | None |
| Hilt, androidx.hilt | 2.60.1 / 1.4.0 | None |
| Coil 3 (compose only, no network module) | 3.6.3 | None; loads local files and in-memory bytes |
| kotlinx coroutines, serialization | 1.11.0 / 1.12.0 | None |

Google Play SDK Index: none of these are listed with data-collection or policy warnings to my knowledge, but the index cannot be queried from here. Check Play Console > Test and release > App bundle explorer after the first upload for SDK warnings. Versions are current per the build log; lint version-nag checks are disabled on purpose (`KotlinAndroid.kt`).

## Network endpoints

| Endpoint | When | Data sent |
|---|---|---|
| User's Jellyfin server: `/Users/AuthenticateByName`, `/System/Info/Public`, `/Users/{id}/Views`, `/Users/{id}/Items`, `/Users/{id}/Items/{id}/UserData`, audio stream URLs | User adds a server; sync at start and every 6 h; during playback | User name, password (sign-in only), device id, access token, listening position |
| User's Audiobookshelf server: `/login`, `/auth/refresh`, `/status`, `/api/libraries`, `/api/libraries/{id}/items`, `/api/items/{id}`, `/api/items/{id}/cover`, `/api/me`, `/api/me/progress/{id}`, streams | Same | Same, plus refresh token |
| `https://openlibrary.org/search.json` | User taps Look up on a book | Book title and author |
| `https://covers.openlibrary.org/b/id/...` | User picks a lookup result | Cover id |

No other hosts. No developer-run backend.

## User and device data

| Data | Read / stored / sent | Where |
|---|---|---|
| Audio files and their tags, folder URIs | Read; metadata stored in Room DB | On device |
| Listening progress, bookmarks, collections, edits, settings | Stored (Room, DataStore); in Google backup; in user export file | On device; progress also synced to the user's own server |
| Cover images | Stored in `files/covers`; in Google backup | On device |
| Server URL, user name, access and refresh tokens, device id | Stored in Room `remote_server`; **included in Google backup** | On device; sent to that server |
| Server password | Sent once at sign-in, not stored | User's server |
| Book title and author | Sent on Look up | Open Library |
| Book audio, for transcript | Fed to the on-device recogniser, not stored, not sent | On device |
| Bookmark text | Sent only through the system share sheet when the user shares (`BookmarksScreen.kt:71`) | User's choice |

No location, contacts, identifiers for ads, or device fingerprinting.

## Native libraries

| Library | From | 16 KB |
|---|---|---|
| `libandroidx.graphics.path.so` | androidx.graphics (via Compose) | Aligned (`0x4000`) |
| `libdatastore_shared_counter.so` | androidx.datastore | Aligned (`0x4000`) |

Both are prebuilt AndroidX binaries, shipped for arm64-v8a, armeabi-v7a, x86, x86_64. No NDK code in the project.

## Open questions for the owner

1. Developer account: personal or organization, created before or after 13 Nov 2023, identity verified?
2. Developer name to show on Play, and the public support email.
3. Store title: "Chapter" alone, or "Chapter: Audiobook Player"? Is the name clear of other listings?
4. Release versionName for the first Play build (suggest `1.0.0`).
5. Countries, and whether the EU is included (affects DSA trader status).
6. Target audience (suggest 18+ or 13+).
7. How many testers can you recruit, and from where?
8. Does an upload keystore already exist?
9. Anything to leave alone?
10. Keep `RECORD_AUDIO` for Text, or drop Text from the first Play release?

## Official pages checked (2026-12-09)

| Page | Used for |
|---|---|
| [Target API level requirements](https://developer.android.com/google/play/requirements/target-sdk) | API 36 for new apps and updates since 31 Aug 2026 |
| [Target API level policy](https://support.google.com/googleplay/android-developer/answer/16561298) | One-year rule |
| [App testing requirements for new personal accounts](https://support.google.com/googleplay/android-developer/answer/14151465) | 12 testers, 14 days continuous, Apply for production |
| [Android developer verification](https://developer.android.com/developer-verification/guides) | Play apps auto-registered; enforcement Sep 2026 (BR, ID, SG, TH), global 2027 |
| [Android vitals](https://developer.android.com/google/play/vitals) | Crash 1.09% / 8% per phone; ANR 0.47% / 8% per phone |
| [16 KB page sizes](https://developer.android.com/16kb-page-size) | Required for target 35+; updates blocked from 1 Feb 2027 |
| [Adaptive quality standards](https://developer.android.com/blog/posts/google-play-adaptive-quality-standards) | Tier 3 baseline from April 2027; 3 foldable screenshots; target 37 from Aug 2027 |
| [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469) | Collection definition, exemptions, policy required for all apps |
| [Foreground service requirements](https://support.google.com/googleplay/android-developer/answer/13392821) | Declaration and video per FGS type; dataSync must be user-initiated |
