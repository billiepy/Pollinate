# Pollinate Manual Testing Guide

This checklist covers all core messaging, music, Listen Together, settings, and updater flows for **Pollinate** (`network.loki.messenger.debug` in `playProd`).

---

## 1. Account Create & Restore

### Create Account
1. Launch Pollinate on a fresh install.
2. On the Landing screen, tap **Create account**.
3. Enter a display name and tap **Continue**.
4. Choose **Fast mode** (Instant) or **Slow mode** (Standard) notifications and tap **Continue**.
5. **Expected:** Account ID (`05...`) is generated, onboarding completes, and the Home music/chats shell opens with no Session Pro or Donate upsells.

### Restore Account
1. Launch Pollinate on a fresh install and tap **I already have an account**.
2. Enter a valid 13-word recovery phrase and tap **Continue**.
3. Wait for swarm sync and choose notification mode.
4. **Expected:** Existing Account ID, display name, contacts, and closed-group memberships restore from the Session swarm.

---

## 2. 1:1 Text & Message Requests

### Message Request Flow
1. From Device A, tap **Chats** → **New Message** (`+`), paste Device B's Account ID (`05...`), and send `"Hello from A"`.
2. On Device B, open **Chats** → **Message Requests**.
3. Tap the request from Device A and tap **Accept** (or **Delete** / **Block**).
4. **Expected:** On Accept, the thread moves to the main Chats list and both devices can exchange messages freely.

### 1:1 Text & Delivery Ticks
1. Send a text message from Device A to Device B.
2. Observe the status indicator on Device A's sent bubble.
3. **Expected:** Status transitions from sending (spinner/clock) → sent (single tick) → read (when Device B opens the chat with read receipts enabled).

---

## 3. Edit, Unsend, Forward & Reactions

### Edit Message
1. Long-press a sent text message → tap **Edit**.
2. Modify the text and send.
3. **Expected:** Both sender and receiver show the updated text with an `"Edited"` label.

### Unsend (Delete)
1. Long-press a sent message → tap **Delete** → **Delete for everyone** (or **Delete for me**).
2. **Expected:** **Delete for everyone** removes the message on both devices; **Delete for me** removes it only locally.

### Forward Message
1. Long-press a message → tap **Forward** → select another 1:1 or group conversation → confirm.
2. **Expected:** The message content/attachment is sent into the target conversation.

### Reactions
1. Long-press a message → tap an emoji from the reaction bar (or `+` to pick any emoji).
2. Tap the reaction pill again to toggle it off.
3. **Expected:** Reaction count updates immediately on both sender and receiver.

---

## 4. Voice & Media Messages

### Voice Message
1. Open a 1:1 or group chat, press and hold the microphone button, record for 3+ seconds, and release.
2. On the receiver, tap play on the voice note.
3. **Expected:** Waveform and duration appear; audio plays back clearly.

### Media (Images / Files)
1. Tap the attachment (`+`) button → choose **Gallery** or **Files**, select an image or file, optionally add a caption, and send.
2. On the receiver, wait for attachment download (spinner) and tap to view.
3. **Expected:** Image thumbnail/preview renders and full media opens cleanly.

---

## 5. Groups & Communities

### Closed Groups (Groups v2)
1. From **Chats** → **New Message** → **Create Group**, select 1+ contacts, enter a group name, and create.
2. Send a text/media message in the group.
3. Open **Chat Details** → promote a member to admin or remove a member.
4. **Expected:** Group members receive invites/updates and messages; Promote and Remove work (note: demoting an existing Groups v2 admin is unsupported by `libsession_util` and surfaces an explanatory message).

### Communities
1. From **Chats** → **New Message** → **Join Community**, enter a community URL and tap **Join**.
2. Send a message and add a reaction in the community.
3. **Expected:** Community messages load, sending and reactions succeed.

---

## 6. Disappearing Messages

1. Open a 1:1 or group **Chat Details** → **Disappearing Messages**.
2. Select **Disappear after read** or **Disappear after send** with a short timer (e.g., 10 seconds) and save.
3. Send a message and wait for the timer to expire.
4. **Expected:** System info message announces the timer change, and the message disappears on both devices after the timer elapses.

---

## 7. Notifications (Instant / Fast Mode & Standard / Slow Mode)

### Instant (Fast Mode / FCM)
1. In **Settings → Notifications**, select **Fast mode**.
2. Verify `FirebasePushService` and `PushRegistrationWorker` register the FCM token (`push.getsession.org`).
3. Background or force-stop the app on Device B and send a message from Device A.
4. **Expected:** Push notification arrives promptly via FCM with the Pollinate white vector small icon.

### Standard (Slow Mode / Background Polling)
1. In **Settings → Notifications**, select **Slow mode**.
2. Background the app and send a message from Device A.
3. **Expected:** Background polling delivers the notification on the next poll cycle without FCM.

---

## 8. Music Playback & Automix

1. Open the **Home** / **Explore** / **Search** tabs and play a track.
2. Open the full-screen player, scrub, toggle shuffle/repeat, and check lockscreen/notification media controls.
3. In **Settings → Automix**, enable Automix (downloads `model_beat_this_final0_q8.onnx` and `model_vocals_umxhq_int8.onnx` from `https://github.com/billiepy/Pollinate/releases/latest/download/model_`).
4. **Expected:** Audio plays smoothly, notification controls use `ic_notification_logo`, and Automix transitions cleanly once models are downloaded.

---

## 9. Listen Together (Session Jam)

1. Play a track, open **Listen Together**, and tap **Start Jam** (select 1+ Session contacts or copy the `<jamId>:<hostAccountId>` code).
2. On Device B, tap **Join** on the jam card in chat or paste the jam code in **Listen Together**.
3. Host pauses, seeks, or skips to the next track.
4. **Expected:**
   - Top-bar RTT pill pings every 15 seconds while the jam is active and displays live Session RTT (`ms`).
   - Playback state, position, and queue stay in sync between host and listeners.
   - In `prod` builds, no `lt_logs.txt` file is created in app storage.

---

## 10. Settings & About

1. Open **Pollinate Settings** and **Session Chat Settings**.
2. Verify **no** Session Pro, Donate, Session Token/Network, Debug Menu, or `getsession.org` links are reachable.
3. Open **About Pollinate** in Settings.
4. **Expected:** Displays the build version, GPL-3.0 license notice, original project & dependency license list, and source-code link (`https://github.com/billiepy/Pollinate`).

---

## 11. Self-Updater

1. Install an older `playProd` build (e.g., `v0.1.0`) configured with `pollinate.updateRepo=billiepy/Pollinate`.
2. Publish a newer tag (e.g., `v0.1.1`) on `billiepy/Pollinate` with `Pollinate-v0.1.1.apk` signed by the same release keystore.
3. Launch the older app.
4. **Expected:** `"Software Update"` dialog appears with `BrandLogo` and `"Pollinate 0.1.1 is available"`, plus the tag's release notes.
5. Tap **Download**: verifies downloaded APK's `packageName` and `GET_SIGNING_CERTIFICATES` SHA-256 match the installed app before launching the installer; mismatched or differently-signed APKs are deleted with `"Update APK failed package or signature verification"`.
