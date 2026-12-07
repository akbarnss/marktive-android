# Contributing to Marktive

Contributions are welcome.

1. Fork the repository and create a feature branch from `main`.
2. Follow Kotlin official code style and keep functions focused.
3. Never commit keystores, API keys, or local environment files (`local.properties`, `*.jks`, `*.keystore`).
4. Run unit tests and lint before opening a pull request:
   `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
5. Describe what was tested and note any device or emulator limitations in your pull request.
