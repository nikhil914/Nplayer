# Data safety form answers

Play Console > Policy and programs > App content > Data safety. Checked against the code on 2026-12-09 (main plus PRs #5 to #8) and Google's definitions in [Data safety help](https://support.google.com/googleplay/android-developer/answer/10787469).

## Data collection and security

| Question | Answer | Why |
|---|---|---|
| Does your app collect or share any of the required user data types? | **No** | Chapter has no developer backend and no SDK that sends data. See below. |
| Is all of the user data collected by your app encrypted in transit? | Not asked when the answer above is No | |
| Do you provide a way for users to request that their data is deleted? | Not asked when the answer above is No | Data is on the device; uninstall or clear storage removes it. |

## Why "No" is accurate

Google defines "collect" as transmitting data off the device. The flows that leave the device are:

| Flow | Data | Why it is not declared |
|---|---|---|
| Sign-in and sync with a Jellyfin or Audiobookshelf server the user adds | User name, password (once), token, random device ID, listening position | Sent only to a server the user chose and typed in, at the user's request. The developer never receives it. Treated as a user-initiated transfer to a service the user controls. |
| Open Library lookup | Book title and author | Only when the user taps Look up; used once to answer the request and not stored by the app (user-initiated, ephemeral). |
| Share bookmark | Bookmark text | System share sheet, user picks the target. |
| Google cloud backup | Library, progress, settings, covers (tokens encrypted with a device-bound key) | Android's own backup, under the user's Google settings. Not sent by the app. |

Speech recognition for "Text" uses `SpeechRecognizer.createOnDeviceSpeechRecognizer` with `EXTRA_PREFER_OFFLINE`; audio and text stay on the device.

Libraries (AndroidX, Media3, Room, WorkManager, Hilt, Coil without its network module, kotlinx) collect nothing.

## If Google disagrees

If review treats the home-server flow as collection, declare instead:

- Personal info > **User IDs** (server user name): collected, not shared, required for that feature, purpose App functionality.
- App activity > **Other actions** (listening position): collected, not shared, optional, purpose App functionality.
- Encrypted in transit: **No** (local servers often use plain HTTP; public addresses default to HTTPS).
- Deletion: users sign out in Settings > Home servers; data on their own server is under their control.

Keep this file, the privacy policy (https://nikhil914.github.io/chapter/privacy/) and the app in sync on every release that changes data handling.
