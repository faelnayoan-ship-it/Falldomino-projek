# NexCode Studio (Android)

Native Android (Kotlin + Jetpack Compose + Material 3) rewrite of **NexCode Studio** — an AI-powered Roblox Luau developer workspace backed by Firebase Authentication, Cloud Firestore, Firebase App Check, and Firebase AI Logic (`Firebase.ai`).

## Features

- **Google Sign-In Authentication**: Credential Manager (`GetSignInWithGoogleOption`) + Firebase Auth (`AuthRepository`) with auto-synced user profiles in Cloud Firestore.
- **AI Luau Chat & RAG Context**: Multi-turn Gemini chat with Roblox presets (`General`, `Architect`, `Auditor`, `Debugger`), optional attached reference images via Android Photo Picker, device Text-to-Speech readout, and local Luau project context injection.
- **Chat History & RAG Projects**: Create, inspect, and delete chat threads and Luau projects/files with static symbol extraction (`LuauAnalyzer`).
- **Script Vault & Code Editor**: Create repositories, upload/edit Luau files, commit new file versions, copy share tokens, and inspect version diffs.
- **Explore & Shared Links**: Browse public repositories, search/filter by category, star, fork into your Vault, and inspect files via share tokens or slugs.
- **Image Studio**: Generate and edit stylized Roblox UI icons and textures using Firebase AI Logic Imagen/Nano Banana models, and save PNGs to the device Gallery.
- **Voice Live Studio**: On-device Android `SpeechRecognizer` (`RECORD_AUDIO`) + `TextToSpeech` conversational loop with Gemini and snapshot saving.
- **3D Block Studio**: Native Jetpack Compose `Canvas` interactive 3D viewport with camera orbit/zoom, R6 Rig, Part Block, Low-Poly Tree, Terrain Slab, Material 3 lighting presets, and snapshot saving.
- **Account, Settings, DANA/GoPay Billing Requests & Owner Console**: Theme switching, preferred model selection, daily usage tracking, manual DANA/GoPay upgrade requests, and an admin/owner dashboard for reviewing billing requests, managing users, and updating `appConfig`.

## Architecture

- **UI**: Jetpack Compose + Material Design 3 + Navigation Compose (`app/src/main/java/com/example/ui/`)
- **State**: `WorkspaceViewModel` + `MutableStateFlow` / `collectAsStateWithLifecycle`
- **Data & AI**: Firebase Auth, Cloud Firestore (`ai-studio-android-rafaelpr-4d088784-99a1-4ddc-a939-546d3ed5a34d`), Firebase App Check, Firebase AI Logic (`app/src/main/java/com/example/data/repository/`)
- **Security Rules & Tests**: `/firestore.rules`, `/firebase-blueprint.json`, `/firestore.test.js`
