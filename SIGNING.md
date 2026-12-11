# Signing

Release APKs and AABs are signed with a key that is not in this repository.

| | |
| --- | --- |
| Alias | `momostack` |
| Certificate DN | CN=MomoStack, O=Ansari Bilal, L=Ahmedabad, ST=Gujarat, C=IN |
| Certificate SHA-256 | `f626934a9843828b4106167174672844529a5ee3c7472982ca6038bb6a13103f` |
| Where the key lives | A private Google Drive folder owned by the project owner, copied into this repository's Actions secrets as `MOMOSTACK_KEYSTORE_B64`, `MOMOSTACK_STORE_PASSWORD`, `MOMOSTACK_KEY_ALIAS`, `MOMOSTACK_KEY_PASSWORD` |

## Which key signed which build

| Build | Tag | Workflow run | Certificate SHA-256 |
| --- | --- | --- | --- |
| 1.0.16 (versionCode 25) | `v1.0.16` | 48772293343 (build, sign, emulator), 48774279678 (publish) | `f626934a9843828b4106167174672844529a5ee3c7472982ca6038bb6a13103f` |

Every build before that was signed with an earlier key whose keystore and password were committed to this public repository, in `keystore/release.keystore` and `app/build.gradle.kts`. That key is public and must be treated as compromised. Its APK assets have been removed from the releases, and the key is still in this repository's git history, so it cannot be un-published.

## What main actually is

The 1.0.15 APK was built from tag `v1.0.15-rc1`, which had never been merged into main; main sat at 1.0.14. That line is merged now, so main is what ships. From here the rule is: a release comes from a tag on main, never from an unmerged branch.

## Verify a download

```sh
apksigner verify --print-certs momostack-release.apk
```

The SHA-256 digest must match the fingerprint above. An APK signed with any other key is not ours.

## Installing over an older build

The signing key changed, so an APK signed with the new key will not install over an older build. Uninstall the old app first; its data goes with it unless it was exported.
