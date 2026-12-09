# Play Console App content answers

Play Console > Policy and programs > App content. Draft for owner review, 2026-12-09.

| Item | Answer |
|---|---|
| Privacy policy | https://nikhil914.github.io/chapter/privacy/ |
| App access | All functionality is available without special access. Note for reviewers: the app plays audiobooks from folders the user picks; home servers are optional and need the user's own Jellyfin or Audiobookshelf server. Put a few public-domain MP3 files (for example from LibriVox) in a folder and pick it in onboarding. |
| Ads | No, the app does not contain ads. |
| Content rating (IARC) | Category: **All other app types**. Violence, sexuality, language, controlled substances, gambling: No. Users interact or share content: No (bookmark share uses the system share sheet only). Shares location: No. Digital purchases: No. Expected rating: Everyone / PEGI 3. |
| Target audience and content | **13-15, 16-17, 18+** (owner decision 2026-12-09). Not designed for children; store listing does not target children. Content rating stays Everyone. |
| News app | No. |
| COVID-19 contact tracing / status | No. |
| Data safety | See `DATA_SAFETY.md`. |
| Government app | No. |
| Financial features | My app doesn't provide any financial features. |
| Health apps | My app does not have any health features. |
| Advertising ID | No, the app does not use an advertising ID. |
| Foreground service permissions | **Media playback**: user starts playback of an audiobook; playback continues with the screen off and in the notification. Video: open a book, press Play, lock the screen, show the media notification. **Data sync**: user adds a folder or taps Rescan; the scan of a large library shows a progress notification. Video: Settings > Library folders > add a folder (or Library > Rescan) and show the notification. Impact if deferred: playback stops / library is incomplete. |
| Other permissions declarations | None needed. `RECORD_AUDIO` is a normal runtime permission, not restricted; explained in the policy. |
| Exact alarms, full-screen intent | Not used. |
| EU Digital Services Act | Distributing in the EU. Trader status: owner decides. The app is free with no monetisation; declaring **not a trader** is allowed if this is not a business activity. A trader must publish address and phone on the listing. |
| Developer verification / package registration | Play-only apps are registered automatically. Complete identity verification when Console asks. |
