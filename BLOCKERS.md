# Stage G Blockers & Session Transport Differences

This file records behaviors from Pollinate's central WebSocket/HTTP Listen Together implementation (`ListenTogether.kt`, `PartySync.kt`) that cannot be ported identically over Session's decentralized swarm/onion messaging transport:

1. **Automatic Host Failover on Unexpected Host Disconnect (`host election`)**
   - In Pollinate's central Go server, the coordinator tracks live WebSocket heartbeats per member and immediately promotes the oldest connected listener to host if the host disconnects or crashes without leaving.
   - Over Session's peer-to-peer/swarm transport without an authoritative central coordinator, there is no shared socket-presence oracle to atomically elect a new host on an unclean host crash. If the host process terminates without sending `LT1 END`, listeners remain in the jam until `ListenTogetherManager.JAM_ACTIVE_IDLE_MS` (10 minutes of no events) expires or they tap Leave.

2. **Pre-Join Live Party Preview for Manually Entered Codes (`HTTP /api/parties/{code}/preview`)**
   - In Pollinate's HTTP server, pasting a 6-character code queried an unauthenticated preview endpoint to inspect active participants, avatars, and party fullness before sending a join request.
   - Because Session jams have no central directory server and all payloads traverse E2EE Session swarms, a joiner pasting `<jamId>:<hostAccountId>` cannot fetch the host's live participant list without first contacting the host. Pasting a code sends `LT1 JOIN` directly and populates the participant roster as soon as the host replies with `LT1 PARTY_STATE`.

3. **Atomic Capacity & Single-Device-Per-Account Presence Across Simultaneous Joins**
   - Pollinate's central server enforced `maxMembers` atomically before issuing a session token and tracked distinct device IDs alongside presence timeouts (`away` vs `connected`).
   - Over Session, capacity is checked sequentially by the host when `LT1 JOIN` messages arrive (with best-effort `LT1 KICK` rejection if full), and member identity uses Session Account ID (`05...`) rather than centralized per-device tokens. When creating a party across multiple 1:1 conversations, control and queue updates fan out over individual swarms rather than a single central broadcast socket.

4. **Session RTT Availability Before Active Peer Contact**
   - When idle on the Listen Together screen before any jam exchange has taken place, Session does not maintain a persistent game/sync socket to compute sub-second peer RTT, so the top-bar ping pill displays `"Session"` until `LT1 PING/PONG` exchanges begin inside a jam (at which point live Session RTT in `ms` is displayed).

---

# Stage H Blockers & Session Platform Constraints

1. **Demoting a Closed Group (Groups v2) Admin Without Removal**
   - In `libsession-util-android` (`network.loki.messenger.libsession_util.util.GroupMember`), all admins hold the group's shared Ed25519 admin private key (`groupIdentitySeed`). Once promoted and accepted (`PROMOTION_ACCEPTED`), `libsession_util` exposes `setPromoted()` and `setRemoved(...)`, with **no API to demote an admin back to a standard member** without removing them from the group and re-inviting as a standard member (per Session's cryptographic group protocol).
   - **UI behavior**: `ChatDetailsSheet` provides Promote and Remove controls and surfaces a clear unsupported message when Demote is tapped (`SessionChatRepository.demoteGroupAdmins` returns an `UnsupportedOperationException`).

2. **Fine-Grained Per-Byte Attachment Download Percentage**
   - Session's `AttachmentDownloadJob` + `AttachmentDatabase` track discrete `AttachmentState` (`DONE`, `DOWNLOADING`, `PENDING`, `FAILED`, `EXPIRED`) rather than streaming per-byte progress callbacks into the database.
   - **UI behavior**: Attachments in `PENDING`/`DOWNLOADING` display a spinning progress badge (`"Downloading…"` / `"Sending…"`), and `FAILED` attachments expose a tap-to-retry action wired to `AttachmentDownloadHandler.retryFailedAttachments`.

---

# Release Action Required: Automix Models

- `AutomixModels.kt` derives its download base URL from `AppBrand.UPDATE_REPO` (falling back to Pollinate's release URL while `UPDATE_REPO` is empty).
- Before setting `UPDATE_REPO` to your own `owner/repo`, you must upload the two Automix model files (downloaded into `~/snap/lxd/41283/automix-models/`) to your own GitHub release as `model_<file>`:
  - `model_beat_this_final0_q8.onnx`
  - `model_vocals_umxhq_int8.onnx`
