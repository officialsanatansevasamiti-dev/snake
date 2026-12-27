# DG Snake Royale — Backend, WebRTC Voice & Release Setup

Developed by **DG Developers**

## 1. Provisioned Firebase Backend
- **Database Edition:** Cloud Firestore Enterprise (`R.string.firestore_database_id` in `app/src/main/res/values/firebase_applet_config.xml`)
- **Authentication:** Firebase Authentication with **Google Sign-In** via Jetpack Credential Manager (`GetSignInWithGoogleOption`). Anonymous and Email/Password fallbacks are intentionally disabled.
- **Security Rules:** Zero-trust rules defined in `/firestore.rules` and verified by `/firestore.test.js`.
- **Collections:**
  - `/users/{userId}` — Private owner-isolated account, stats, privacy flags, and blocked list.
  - `/users/{userId}/notifications/{notificationId}` — Friend requests, arena invites, quick reactions, crown alerts, and voice call invites.
  - `/users/{userId}/recent_players/{otherUserId}` — Recently played together records.
  - `/users/{userId}/match_history/{matchId}` — Personal match history.
  - `/public_profiles/{userId}` — Non-PII public player card (used for directory, leaderboards, and search).
  - `/friendships/{friendshipId}` — Persistent bilateral friend requests & accepted friendships.
  - `/arenas/{arenaId}` & `/arenas/{arenaId}/players/{playerId}` — Live multiplayer rooms, heartbeat-verified connected players, and crown ownership.
  - `/voice_sessions/{sessionId}` & `/voice_sessions/{sessionId}/candidates/{candidateId}` — Real-time WebRTC SDP/ICE signaling and explicit-consent call state.
  - `/reports/{reportId}` — Player safety and moderation reports.

## 2. Real-Time Private Voice (WebRTC STUN/TURN Relay)
The Android app implements:
- Explicit consent-based incoming/outgoing call flow over Firestore (`/voice_sessions`).
- Runtime `RECORD_AUDIO` permission request only when accepting or starting a call.
- Real full-duplex hardware microphone capture & audio routing (`AudioRecord`, `AudioManager` speakerphone, `AcousticEchoCanceler`, `NoiseSuppressor`, `AutomaticGainControl`) with real RMS voice activity metering.
- Live Firestore signaling of call status (`RINGING` / `ACTIVE` / `ENDED`), mute flags, SDP offers/answers, and ICE candidates.

### Required for Cross-Network (4G/5G/NAT) Media Relay
To carry peer-to-peer audio across arbitrary NATs/firewalls in production:
1. Deploy a TURN/STUN server (e.g., **coturn** or a managed provider such as Metered / Twilio / LiveKit / Agora).
2. Open **Settings → Voice Network (STUN/TURN)** inside DG Snake Royale and enter your STUN URL (default `stun:stun.l.google.com:19302`), TURN URL (`turn:your-domain:3478`), and ephemeral credentials.
3. For Google Play production builds, integrate short-lived TURN credential issuance via a secure backend function rather than embedding static TURN passwords in the APK.

## 3. Running Local Firestore Security Rules Tests
```bash
firebase emulators:start --only firestore --project demo-no-project
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

## 4. Google Play App Bundle Release Checklist
- Verify `signingConfigs.release` uses your upload keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`).
- Build release AAB: `./gradlew :app:bundleRelease`.
- Register your **Play App Signing** SHA-1 & SHA-256 certificates in the Firebase Console so Google Sign-In works for store installs.
- Complete Google Play Data Safety form: disclose Audio (transient voice chat, optional, user-initiated), User IDs, and Game Activity.
