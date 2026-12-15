# 90-Second Demo Video Script & Shot List

**Target Runtime**: `90 seconds`  
**Core Message**: *NearBy Alert wakes bus passengers in Dhaka before their stop—even on unannounced detours, locked in a pocket, and with zero mobile data.*  
**Fallback Note**: If filming inside a moving bus has weak mobile data or indoor venue demo constraints, use the mock-location route simulation (`docs/TESTING_CHECKLIST.md`) on a real device for Shot 3–5 while filming live B-roll on a real bus!

---

| Time | Shot # & Visual | On-Screen Action / Device State | Spoken Narration (Voiceover / Presenter) |
| :--- | :--- | :--- | :--- |
| **0:00 – 0:12** | **Shot 1: Real Bus Hook** | Handheld/over-shoulder shot inside a crowded Dhaka bus (or evening highway coach) showing passenger drowsy against window; phone pulled from pocket. | *"If you fall asleep on a bus in Dhaka or take a local bus whose route suddenly detours, you miss your stop—because conductors only shout once."* |
| **0:12 – 0:25** | **Shot 2: 3-Tap Setup** | Screen recording of **Home** → tap **Set Destination** → search **Farmgate** / drop pin on free OpenStreetMap → select **`500 m`** radius chip → confirm alarm. | *"I built NearBy Alert to wake you before your stop in three taps. Pick any point on OpenStreetMap or search offline Dhaka hubs, choose a radius from 10 meters to 20 kilometers, and lock your phone."* |
| **0:25 – 0:42** | **Shot 3: Offline Proof (Airplane Mode)** | Pull down Quick Settings on phone → turn **Airplane Mode ON** (`No internet`, `GPS` stays ON). Return to **Active Tracking Screen** showing live Haversine distance countdown, straight-line connector, and adaptive `LocationPolicy` status pill. Lock the phone screen cleanly (`Power button`) and slide into pocket. | *"Now mobile data is completely off—Airplane Mode is on. Unlike route-based map apps, NearBy Alert computes straight-line Haversine distance locally with zero network dependency. Its adaptive duty-cycling policy slows polling far away—and never switches off in Dhaka traffic."* |
| **0:42 – 0:58** | **Shot 4: Multi-Layer Reliability & Bangla Voice** | Approaching `500 m` threshold with screen still locked: notification chimes and spoken Bangla cue plays clearly (*"আপনার গন্তব্য পাঁচশ মিটার দূরে"*). Show quick split/cutaway to **Geofence + WorkManager Watchdog + Keep It Working** OEM settings screen. | *"Approaching 500 meters, the app speaks a Bangla voice countdown over the alarm stream. Under the hood, a Play Services geofence backup and watchdog guard against Xiaomi, Oppo, and Infinix background killers."* |
| **0:58 – 1:18** | **Shot 5: Locked Screen Alarm Firing** | Phone inside/out of pocket with **screen locked**: second consecutive GPS fix inside radius wakes screen immediately (`AlarmActivity` over lock screen), siren ramps up (`USAGE_ALARM`), phone vibrates, and spoken Bangla arrival cue plays (*"আপনার গন্তব্য এসে গেছে। নামার জন্য প্রস্তুত হোন।"*). Tap **I'm Awake / Stop Alarm**. | *"Inside your chosen radius—after double-fix accuracy filtering stops false GPS jumps—the full-screen alarm bypasses Silent Mode over the lock screen, vibrates, and speaks Bangla arrival cues without ever replacing the safety siren."* |
| **1:18 – 1:30** | **Shot 6: Community Stops & Outro** | Show **Suggest this stop** (English + বাংলা) / **Settings** privacy toggle ("0 GPS tracks uploaded") + Architecture card (`81 unit tests`, `MIT Open Source`). | *"Passengers can optionally share Bangla stop names via Postgres/PostGIS with zero trip history ever leaving the phone. Tested with 81 automated unit and safety-invariant tests—check the repo and docs for the full case study."* |

---

## Quick Recording Checklist (Before Pressing Record)
- Switch system **Do Not Disturb / Silent** ON (or show volume muted) beforehand if demonstrating `USAGE_ALARM` bypass, and ensure external mic picks up phone speaker cleanly.
- If showing **Community Stops**, confirm whether showing offline queueing (Airplane Mode ON) or two-device live sync (`SUPABASE_URL` configured).
- Keep all screen text readable (`Dark` or `Light` theme depending on ambient bus lighting).
