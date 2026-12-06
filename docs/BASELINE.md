# Application Bible — candidate v0.2

## Authority and assumptions
Explicit: native Android, public source, Secret Hitler board-game adaptation. Source of rules: supplied Secret_Hitler_Rules.pdf (pp 2–6) and Secret_Hitler_Print_and_Play.pdf (pp 10–13). Reference hashes in evidence/. Visual reference pages 1–13 inspected as a contact sheet, boards individually rendered. Adopted by user: native Android, local-first, shared-device play, local multiplayer and AI opponents. Solo play is a v1.0 requirement. Candidate choices: Android 8+, memory-only match for current slice, temporary application ID org.jmc.secrethitler. User authorized Git-based CI testing and a debug APK; no accessible target repository or app-store release authority established.

## User journeys / acceptance
| ID | Journey and obstacle | Acceptance | Evidence |
|---|---|---|---|
| R01 | Start with correct rules, 5–10 players | Official distributions, board powers | PASS JVM assertions |
| R02 | Know only allowed secrets | Role knowledge and actor-filtered views; no early final reveal | PASS engine checks; UI privacy pending |
| R03 | Elect a government | Eligibility, majority, tracker, simultaneous reveal | Partial: simulation covers, targeted edge tests pending |
| R04 | Enact policies | Correct hand sizes, card conservation, veto | PASS sampled engine checks; targeted edge tests pending |
| R05 | Use executive powers | All four exercised; investigation only loyalty | PASS sampled engine checks; special rotation and repeat investigation explicit tests pending |
| R06 | Finish game | All four end conditions, final roles | PASS sampled engine checks |
| R07 | Use Android phone | Debug APK builds, installs, all actions playable | NOT RUN |
| R08 | Recover match on lifecycle interruption | Private screen hidden and resumable or clearly declared loss | PARTIAL source only; process death loses match |
| R09 | Use accessible faithful presentation | TalkBack, large text, contrast, rotation, original-inspired assets | NOT RUN |
| R10 | Security | Source, dependency, artifact, device and release gates | PARTIAL manual source review only |
| R11 | Local network multi-device | Authenticated seats, only private projection sent, replay protection, reconnect, host disconnect | Proposed / not implemented |
| R12 | Solo play | Bots operate only from own knowledge, no state oracle, plausible discussion and actions | JVM bot simulations PASS; Android UI and conversational depth pending |

## ADR-001: Pure Kotlin engine and native Compose adapter
One authoritative process owns role/deck/vote state. PublicState and PrivateView are separate copies; private views are restricted to the current local seat. Use SecureRandom default; injected RNG for tests only. Pass-play uses UI trust, not real authentication. Network adapter must not serialize Game, accept caller-controlled seat IDs, or transmit role lists/deck. Proposed LAN pairing with authenticated session, versioned commands, monotonic event versions and idempotency; evaluate mature TLS/transport library and Android permissions after architecture approval. Host has full secret state; a malicious host is outside initial trust model and must be disclosed or addressed by separately reviewed protocol. No cloud. Alternative centralized relay adds infrastructure and data retention; alternative distributed trust adds substantial cryptographic complexity. Keep network adapter separate and no network permission until required.

## Visual canon (draft, not approved art)
Original art uses stylized animal characters, engraved framing, compact policy tiles, bold typographic hierarchy and black/white print-friendly tracks. Retain the tabletop feeling, not a generic chat interface. Proposed dark charcoal, parchment, muted blue and muted red; always pair colors with words/icons. Card backs identical by class; role art hidden until reveal; party membership visually distinct from secret role; never glamorize fascism or use real-world extremist symbols as decoration. Assets to register: role cards (3), membership cards (2), ballot cards (2), policy cards (2), backs, office placards (2), policy tracks (4), power icons (4), launcher mark. Genuine vector SVG masters for flat graphics, native Android VectorDrawable or Compose geometry derivatives, no bitmap-wrapped SVG. Any painted portrait is a separately qualified raster master. No artwork is marked approved; the current UI is text and native controls only. Screen size 360dp and 600dp, large font and TalkBack checks required. Maintain asset revision IDs, provenance and license notices. No publication raster assets included.

## Release plan
S01 rules and engine tests; S02 Android vertical slice compile, lint, install and device test; S03 visual assets and lifecycle; S04 private-information bots and discussion; S05 authenticated LAN; S06 dependencies, accessibility, security, reproducible release and distribution rights. Do not promote this checkpoint to v1.0. Next executable action: put candidate into authorized Git repo, pin CI actions, run build, inspect logs and repair; test emulator and physical Android phone.

## ADR-002: Offline decision agents (v0.2)
Each seat has a distinct Bot instance; decisions receive PublicState and the actor-filtered PrivateView, not a Game instance. The trusted BotTable adapter validates the current actor and uses existing game command guards. Bot memory includes its own role, known allies, investigation results, public observations and short-lived policy peek. Six heuristic profiles vary caution/bluffing; three difficulty settings vary randomized mistakes. No generative model, new network permissions, model downloads or cloud services. Public comments are scripted and only generated during nomination. Bots do not receive human statements yet; repeated profiles are possible above six bots. Actual strategic strength and enjoyment require human playtesting, and the host remains trusted.

## Acceptance evidence, v0.2
R12a: 720 simulated matches spanning 5–10 seats, three difficulty levels, all-bot, one simulated-human seat, and two simulated-human seats; all four victory conditions and all action phases observed. PASS. R12b: actor-specific views and no partial ballot disclosure checked in simulations; PASS for covered cases. R12c: Android solo/mixed setup and automated bot dispatch implemented in source; NOT RUN Android compile/install. R12d: interactive human-to-AI discussion and calibrated difficulty; NOT COMPLETE. R12e: pause/resume and persistent match recovery; NOT COMPLETE. No device test, release certification, or GitHub publication. See evidence/ci-handoff.md for the subsequent CI preparation and fresh local tests.
