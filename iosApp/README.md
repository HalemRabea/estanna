# iosApp (phase 2)

Not created yet — do this on a Mac with Xcode when Android v0.1 is out.

1. In Android Studio (with the Kotlin Multiplatform plugin) or from the KMP wizard, generate an `iosApp` Xcode project and point it at the `EstannaUi` framework built by `:ui`.
2. Show the shared UI with `ComposeUIViewController { EstannaApp(analyzer = ...) }`.
3. Implement `LlmEngine` in Swift with LiteRT-LM's Swift API (same Gemma model as Android → same eval numbers), and expose it to Kotlin.
4. Optional fast path: Apple Foundation Models — only if the device language is supported; check `SystemLanguageModel` availability at runtime.
5. Add a **Share Extension** (hand off to the main app for LLM analysis — extensions have tight memory limits).
6. Add a **Message Filter Extension** (IdentityLookup) that runs only `:core`'s `RulesEngine` — it's dependency-free for exactly this reason.
