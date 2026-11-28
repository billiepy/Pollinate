# Stage G Blockers & Session Transport Differences

This file records behaviors from BitChord's central WebSocket/HTTP Listen Together implementation (`ListenTogether.kt`, `PartySync.kt`) that cannot be ported identically over Session's decentralized swarm/onion messaging transport:

1. **Automatic Host Failover on Unexpected Host Disconnect (`host election`)**
   - In BitChord's central Go server, the coordinator tracks live WebSocket heartbeats per member and immediately promotes the oldest connected listener to host if the host disconnects or crashes without leaving.
   - Over Session's peer-to-peer/swarm transport without an authoritative central coordinator, there is no shared socket-presence oracle to atomically elect a new host on an unclean host crash. If the host process terminates without sending `LT1 END`, listeners remain in the jam until `ListenTogetherManager.JAM_ACTIVE_IDLE_MS` (10 minutes of no events) expires or they tap Leave.

2. **Pre-Join Live Party Preview for Manually Entered Codes (`HTTP /api/parties/{code}/preview`)**
   - In BitChord's HTTP server, pasting a 6-character code queried an unauthenticated preview endpoint to inspect active participants, avatars, and party fullness before sending a join request.
   - Because Session jams have no central directory server and all payloads traverse E2EE Session swarms, a joiner pasting `<jamId>:<hostAccountId>` cannot fetch the host's live participant list without first contacting the host. Pasting a code sends `LT1 JOIN` directly and populates the participant roster as soon as the host replies with `LT1 PARTY_STATE`.

3. **Atomic Capacity & Single-Device-Per-Account Presence Across Simultaneous Joins**
   - BitChord's central server enforced `maxMembers` atomically before issuing a session token and tracked distinct device IDs alongside presence timeouts (`away` vs `connected`).
   - Over Session, capacity is checked sequentially by the host when `LT1 JOIN` messages arrive (with best-effort `LT1 KICK` rejection if full), and member identity uses Session Account ID (`05...`) rather than centralized per-device tokens. When creating a party across multiple 1:1 conversations, control and queue updates fan out over individual swarms rather than a single central broadcast socket.

4. **Session RTT Availability Before Active Peer Contact**
   - When idle on the Listen Together screen before any jam exchange has taken place, Session does not maintain a persistent game/sync socket to compute sub-second peer RTT, so the top-bar ping pill displays `"Session"` until `LT1 PING/PONG` exchanges begin inside a jam (at which point live Session RTT in `ms` is displayed).
