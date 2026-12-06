# استنّى — Estanna

**Check any message before you transfer money or tap a link. 100% on-device, works offline.**

Estanna is an open-source Android (and later iOS) app that tells you whether an SMS, WhatsApp
message, Facebook post or screenshot is a scam, **explains why in simple Egyptian Arabic**, and
tells you what to do next. Messages never leave your phone.

> Phone scams in Egypt (fake InstaPay staff, fake bank calls, wallet "wrong transfer" tricks, fake
> delivery fees) keep evolving. Estanna is built for the moment *before* someone sends the code.

## How it works

```
             ┌─────────────────────────── shared (Kotlin Multiplatform) ───────────────────────────┐
 Share / ──▶ │  core: RulesEngine (Arabic normalizer, link checks, red-flag rules)  ← every phone  │
 Paste       │  ai:   HybridScamAnalyzer ─▶ LlmEngine (optional, on-device)         ← capable phones│
             │  ui:   Compose Multiplatform screens (RTL, elder-friendly)                          │
             └──────────────────────────────────────────────────────────────────────────────────────┘
                 androidApp: share target · LiteRT-LM (Gemma 4 E2B) · optional model download
                 iosApp (phase 2): Share + Message Filter extensions · LiteRT-LM Swift
```

| Layer | Runs on | Purpose |
|---|---|---|
| 1. Rules | every phone, instant | OTP/PIN requests (with negation handling), look-alike brand links, shorteners, urgency, threats, prizes, transfer requests |
| 2. Local LLM | phones with ≥6 GB RAM, after optional ~2.6 GB download | explains in Egyptian Arabic, reads screenshots, catches what rules miss |

**Safety policy:** the model may make a verdict *stricter*, but can only soften a rules verdict by
one step. "What to do" actions are fixed text — the model never generates phone numbers or links
(and any it writes are stripped).

## Project structure

```
core/        pure Kotlin, no dependencies (also runs inside the future iOS Message Filter extension)
ai/          ScamAnalyzer, PromptBuilder, LlmResponseParser, dataset eval (jvmTest)
ui/          Compose Multiplatform UI
androidApp/  MainActivity (share intents), LiteRtLmEngine, ModelManager
data/        samples.jsonl — labelled scam / legit messages (the eval set)
iosApp/      phase 2 — see iosApp/README.md
```

## Getting started

1. Open the folder in **Android Studio** (with the Kotlin Multiplatform plugin). Let it sync; accept
   suggested version upgrades in `gradle/libs.versions.toml` if any (keep Kotlin / AGP /
   Compose Multiplatform compatible).
2. Run the tests and the dataset eval:
   ```bash
   ./gradlew :core:jvmTest :ai:jvmTest
   ```
3. Run `androidApp` on a device. Share any message to "افحص باستنّى", or paste it.
4. (Optional) Tap **نزّل الشرح الذكي** to download the model. First verify `ModelManager.MODEL_URL`
   (see the TODO there).

## Current results (rules layer, seed dataset)

| Metric | Value |
|---|---|
| Samples | 30 (18 scam / 12 legit) — synthetic seed, replace with real ones |
| Scams caught (scam or suspicious) | 16 / 18 (88.8%) |
| False alarms (legit marked scam) | 1 / 12 (8.3%) |

Every change to rules or prompts must keep `DatasetEvalTest` green. Update this table in the PR.

## Good first issues (found by the eval)

- [ ] **Verify official domains** in `BrandCatalog` from each organization's official sources (currently empty on purpose).
- [ ] **Missed s018:** "ممكن تبعتلي … الكود" — Egyptian imperfect verb forms (تبعتلي، تقولي، تبعته) aren't matched by the `ابعت` stem.
- [ ] **Missed s013:** fake job offers — rules alone are weak here; a job-scam phrase rule or the LLM layer should catch it.
- [ ] **False alarm l009:** "Share it with your driver" (Uber ride code) — a legit request to share a code. Consider a context exception, and measure the LLM layer on it.
- [ ] Collect 200+ **real** Egyptian samples (public warnings, news screenshots, opt-in submissions) with personal data removed.
- [ ] Observe `DownloadManager` progress; verify SHA-256 of the model after download.
- [ ] Measure Gemma E2B latency & memory on a budget and a mid-range phone; tune `DevicePolicy`.
- [ ] Elder mode toggle, text-to-speech readout.
- [ ] Gemini Nano engine (ML Kit GenAI Prompt API) as a fast path on supported devices.

## Privacy

- No analytics, no accounts, no server. The only network call is the optional one-time model download.
- Shared screenshots are copied to the app's cache only for the check.

## Contributing data

Add lines to `data/samples.jsonl`:
```json
{"id":"s019","label":"scam","category":"otp_theft","source":"public-warning","text":"..."}
```
Remove names, phone numbers and account numbers before committing.

## License

Choose **Apache-2.0** when creating the GitHub repo ("Add a license"). Gemma 4 is also Apache-2.0 per Google's model page — still, the repo never contains model files; the app downloads them.
