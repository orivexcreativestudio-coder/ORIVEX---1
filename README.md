# ReelCraft — Free AI Video Creator & Mobile Video Editor

**ReelCraft** is a 100% free, local-first Android application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room Database**, **DataStore**, **MediaCodec / MediaMuxer**, **Android TextToSpeech**, **MediaRecorder**, and **Firebase AI Logic** (no user API keys, coins, credits, or subscriptions required).

## Architecture Overview

- **`ui/theme/`** — Obsidian dark cinema palette (`Color.kt`), locally bundled Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono` in `Type.kt`), and centralized M3 `ReelCraftTheme`.
- **`core/`** — `AppCheckInit.kt` (Firebase App Check debug & release initialization), `HardwareDetector.kt` (RAM, CPU, storage, MediaCodec H.264/HEVC/AAC inspection, and honest capability matrix), `PreferencesManager.kt` (DataStore settings).
- **`data/`** — Complete domain models (`Models.kt`), local Room SQLite database (`AppDatabase.kt`), and reactive repository (`ProjectRepository.kt`).
- **`ai/`** — `AiStudioService.kt` powered by Firebase AI Logic (`gemini-4-hydrogen` with automatic split-timeout failover to `gemini-3.5-flash-lite`) using strict structured JSON schemas for:
  - Text-to-Video Storyboard & Character Consistency Planning
  - Single-Scene Regeneration (preserving locked characters)
  - Natural-Language In-Editor AI Editing Assistant (executes real timeline commands)
  - Character-Locked Keyframe Prompt Studio
- **`media/`** — 100% offline local media engines & modular generation adapters:
  - `providers/VideoGenerationProvider.kt`: Modular adapter interface supporting **Text-to-Video**, **Image-to-Video**, character consistency seeds, and real health checks.
  - `providers/LocalMotionVideoProvider.kt`: Default 100% free offline engine staging consistent character palettes & attached clips/photos.
  - `providers/SelfHostedOpenSourceProvider.kt`: Real HTTP client connecting to your own free open-source GPU server (Wan 2.1, LTX-Video, CogVideoX, SVD, or ComfyUI bridge).
  - `LocalMotionSceneRenderer.kt`: Scene-aware animated Canvas renderer (parallax environments, consistent stylized character blocking driven by timestamped actions, and dialogue-synced speaking indicators).
  - `AudioDecoder.kt`: Multi-format PCM decoder (WAV, M4A, AAC, MP3) so recorded mic voiceovers and imported music mix directly into exported MP4s.
  - `VideoRenderEngine.kt`: Shared Canvas live preview + real on-device `MediaCodec` H.264/AAC `.mp4` exporter, color correction matrix, Ken Burns camera motion, transitions, burned-in subtitles, auto-ducked audio mixing, `MediaStore` gallery save, and `FileProvider` sharing.
  - `ProceduralAudioEngine.kt`: Generates royalty-free 16-bit PCM WAV background music beds and SFX (door open, knock, laughter, applause, footsteps, classroom ambience, whoosh, chime, bell, shutter).
  - `VoiceEngine.kt`: On-device `TextToSpeech` preview and offline WAV file synthesis with per-character voice matching across installed system voice packs.
  - `VoiceRecorder.kt`: Microphone `.m4a` voiceover recording gated behind runtime `RECORD_AUDIO` permission.
- **`ui/components/Mp4PreviewPlayer.kt`** — Reusable in-app MP4 preview player with custom Play/Pause, Replay, Seek, Mute, and timecode controls.
- **`ui/screens/`** — All 10 requested sections organized cleanly with adaptive `NavigationBar` (phones) / `NavigationRail` (tablets/foldables):
  1. Home Dashboard (`StudioDashboardScreen`)
  2. AI Video Generator (`GeneratorScreen` — Tab 1)
  3. Keyframe / Image Prompt Studio (`GeneratorScreen` — Tab 2)
  4. Multitrack Video Editor (`EditorScreen`)
  5. My Projects (`LibraryScreen` — Tab 1)
  6. Media Library (`LibraryScreen` — Tab 2)
  7. Voice Library (`LibraryScreen` — Tab 3)
  8. Music & SFX Library (`LibraryScreen` — Tab 4)
  9. Export Center (`ExportScreen`)
  10. Settings & Hardware/Model Guide (`SettingsScreen`)

## Honest Hardware & Free AI Model Guide

| Feature | Active Engine | Offline? | Notes / Desktop Upgrade Path |
| --- | --- | --- | --- |
| Storyboard, Character & Action Planning | Firebase AI Logic (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`) | No | Free tier via App Check; zero API keys or user credits |
| AI Editing Assistant | Firebase AI Logic structured commands | No | Executes real timeline edits with Undo/Redo |
| Voiceover Synthesis (TTS) | Android System `TextToSpeech` | Yes | Desktop upgrade: **Kokoro-82M** or **Piper TTS** |
| Voiceover Recording & Dictation | `MediaRecorder` + `SpeechRecognizer` | Yes | Desktop upgrade: **Whisper.cpp / Faster-Whisper** |
| Music & Sound Effects | Procedural 16-bit PCM WAV Engine | Yes | Desktop upgrade: **MusicGen / AudioLDM 2** |
| Video Editing & MP4 Export | `MediaCodec` (H.264/AAC) + `MediaMuxer` | Yes | Hardware-accelerated when available |
| Photorealistic Text-to-Video Diffusion | Character-locked prompt export + animatic | — | Mobile GPUs cannot run 10B+ diffusion models. Recommended desktop GPU models: **Wan 2.1**, **LTX-Video**, **CogVideoX** (12–24 GB VRAM) |
| Neural Lip-Sync / Matting | Planned adapter | — | Recommended desktop GPU models: **SadTalker**, **LivePortrait**, **RVM** (8+ GB VRAM) |

## Permissions & Privacy

- `INTERNET` / `ACCESS_NETWORK_STATE`: Used only when invoking AI planning or the AI editing assistant.
- `RECORD_AUDIO` (runtime): Requested only when you tap **Record VO** to record microphone voiceovers.
- **Zero broad gallery permissions**: Imports use Android's official zero-permission Photo Picker and `OpenDocument`. Exports save to `Movies/ReelCraft` via `MediaStore`.
- All projects, media clips, audio tracks, and MP4 exports stay locally on your device.
