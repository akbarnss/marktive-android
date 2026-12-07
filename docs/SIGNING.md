# Release Signing Guide

To publish signed release APKs that can upgrade cleanly over previous versions, keep your signing keystore safe and never commit it to Git.

## 1. Generate a Keystore

```bash
keytool -genkeypair -v \
  -keystore marktive-release.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias marktive
```

## 2. Configure GitHub Secrets

Encode the keystore to Base64 and add these four repository secrets in GitHub Settings > Secrets and variables > Actions:

- `KEYSTORE_BASE64`: Base64 content of `marktive-release.jks`
- `KEYSTORE_PASSWORD`: Keystore password
- `KEY_ALIAS`: `marktive`
- `KEY_PASSWORD`: Key password

## 3. Trigger a Release

Push a version tag matching `v*` (for example `v1.0.0`) to trigger `.github/workflows/build-apk.yml`.
