# ResCheck Release & Multi-Form-Factor Play Console Guide

ResCheck ships all supported Android form factors under a **single Google Play listing (`com.harrikirik.rescheck`)** and the **same Play upload signing key**, built as two separate Android App Bundles (`.aab`) from this repository:

- **`:ResCheck`** → Phone, Tablet, Foldable, Desktop/ChromeOS, Android TV, and Android XR (`minSdk 24`)
- **`:wear`** → Standalone Wear OS watch app (`minSdk 30`, `android.hardware.type.watch`, `standalone = true`)

---

## 1. Shared Versioning Model

All version numbers are controlled in one file: [gradle/versioning.gradle](gradle/versioning.gradle).

```groovy
versionMajor = 5
versionMinor = 1
versionPatch = 0
versionBuild = 0
```

| Field | Allowed Range | Purpose |
| --- | --- | --- |
| `versionMajor` | `0..99` | Breaking or major milestone releases |
| `versionMinor` | `0..99` | Feature releases (e.g. adding Wear OS in `5.1.0`) |
| `versionPatch` | `0..99` | Bug fixes and polish releases |
| `versionBuild` | `0..9` | Same-version re-upload hotfix digit when `versionName` stays unchanged |

### Version Code Formulas

Google Play requires every uploaded AAB under `com.harrikirik.rescheck` to have a **globally unique `versionCode`**, even across different form-factor tracks. `gradle/versioning.gradle` separates the two ranges by `10,000,000`:

- **Shared `versionName`**: `"$versionMajor.$versionMinor.$versionPatch"`
- **`:ResCheck` `versionCode`** (`computeBaseVersionCode()`): `versionMajor * 100000 + versionMinor * 1000 + versionPatch * 10 + versionBuild` (`xxyyzzw`)
- **`:wear` `versionCode`** (`computeWearVersionCode()`): `10_000_000 + computeBaseVersionCode()` (`10xxyyzzw`)

### Concrete Examples

| `versionName` | `versionBuild` (`w`) | `:ResCheck` `versionCode` | `:wear` `versionCode` | Typical Scenario |
| --- | --- | --- | --- | --- |
| `5.0.0` | `0` | `500000` | `10500000` | Initial major release |
| `5.1.0` | `0` | `501000` | `10501000` | Feature release shipping both mobile/TV/XR and Wear OS |
| `5.1.0` | `1` | `501001` | `10501001` | Re-uploading a fixed build without changing `versionName` |
| `5.1.1` | `0` | `501010` | `10501010` | Patch release (either or both tracks) |

Because `:ResCheck` stays strictly below `10,000,000` (up to major version `99`) and `:wear` starts at `10,000,000`, the two modules can never collide—even if you ship multiple mobile patches without releasing a new Wear OS build, or vice versa.

---

## 2. Pre-Release Verification & Build Commands

Run local checks before tagging or triggering a release build:

```powershell
# 1. Static analysis & formatting (Detekt, ktlint, Checkstyle across all modules)
.\gradlew checkCode

# 2. Local JVM unit tests across all modules
.\gradlew :core-specs:testDebugUnitTest :ResCheck:testDevelopmentDebugUnitTest :ResCheck:testPlayStoreDebugUnitTest :wear:testDevelopmentDebugUnitTest :wear:testPlayStoreDebugUnitTest

# 3. Release lint (enforces strict MissingTranslation across all 10 locales)
.\gradlew :core-specs:lintRelease :ResCheck:lintPlayStoreRelease :wear:lintPlayStoreRelease

# 4. Build Play Store release AABs/APKs + playStoreDebug for both :ResCheck and :wear
.\gradlew buildAllRelease
```

*(On macOS/Linux, replace `.\gradlew` with `./gradlew`. For local side-by-side QA builds signed with `debug.keystore` under `com.harrikirik.rescheck.develop`, run `.\gradlew buildQA`.)*

### Release Output Paths

| Module | Release AAB Path | R8 Mapping Path |
| --- | --- | --- |
| `:ResCheck` | `ResCheck/build/outputs/bundle/playStoreRelease/ResCheck-<versionName>-playStore-release.aab` | `ResCheck/build/outputs/mapping/playStoreRelease/mapping.txt` |
| `:wear` | `wear/build/outputs/bundle/playStoreRelease/ResCheck-wear-<versionName>-playStore-release.aab` | `wear/build/outputs/mapping/playStoreRelease/mapping.txt` |

> **Flavor & signing note:** `buildAllRelease` builds only the **`playStore`** flavor (`playStoreRelease` AAB/APK plus `playStoreDebug` APK for release testing) and skips `development` builds for faster CI runs. When running locally without `CI=true`, both `ResCheck/build.gradle` and `wear/build.gradle` fall back to `ResCheck/signing/debug.keystore` for `releaseSigning`. For Play Store uploads signed with the production upload key, trigger the **`play-store-release-builds`** workflow in [codemagic.yaml](codemagic.yaml) from the `main` branch (which injects `CM_KEYSTORE_*` and archives both `.aab` bundles and mapping files).

---

## 3. Publishing Both AABs in Google Play Console

### Key Rule: Separate Form-Factor Tracks, Same App Listing

**Do not upload both `.aab` files into the same release.** Google Play uses dedicated **form-factor tracks** under `com.harrikirik.rescheck`:

- **Standard tracks** *(Phone, Tablet, Foldable, ChromeOS, Android TV, Android XR)* → upload **`ResCheck-<versionName>-release.aab`** (`versionCode = xxyyzzw`)
- **Wear OS-only tracks** *(Wear OS devices)* → upload **`ResCheck-wear-<versionName>-release.aab`** (`versionCode = 10xxyyzzw`)

### One-Time Wear OS Setup (First Wear OS Release Only)

1. Open your app in **Google Play Console** → **Test and release → Setup → Advanced settings → Form factors**.
2. Click **Add form factor** → select **Wear OS**.
3. Upload Wear OS store screenshots under **Grow users → Main store listing** (Play requires at least 1 square `1:1` screenshot `≥ 384 px`, no circular mask or alpha channel). Four Play-ready `454 × 454 px` 24-bit RGB (`WO-G5`-compliant) PNGs are ready in [`store-listing/screenshots/wear/`](store-listing/README.md).
4. Switch the form-factor selector (top right of the Testing / Release pages) to **Wear OS only**, upload `ResCheck-wear-<versionName>-release.aab` to a **Closed testing** track first, and submit for **Wear OS opt-in / quality review**.
5. Once opted in and tested, promote or release to the **Wear OS only → Production** track.

### Standard Release Workflow (Ongoing Releases)

1. Bump `versionMajor` / `versionMinor` / `versionPatch` (or `versionBuild`) in [gradle/versioning.gradle](gradle/versioning.gradle).
2. Run local checks (`checkCode`, unit tests, release lint), merge to `main`, and run the Codemagic **`play-store-release-builds`** workflow.
3. Download both `.aab` artifacts from the build output:
   - `ResCheck-<versionName>-playStore-release.aab`
   - `ResCheck-wear-<versionName>-playStore-release.aab`
4. **Release mobile / tablet / foldable / desktop / TV / XR**:
   - In Play Console, open your target track (e.g. **Production** or **Internal testing**) with the form-factor selector set to **Standard**.
   - Create a release and upload **`ResCheck-<versionName>-playStore-release.aab`**.
5. **Release Wear OS** *(when Wear changes or you want versions aligned)*:
   - On the same Testing or Production page, change the top-right form-factor selector to **Wear OS only**.
   - Create a release and upload **`ResCheck-wear-<versionName>-playStore-release.aab`**.
6. Submit changes in **Publishing overview**.

### Releasing Tracks Independently

You do **not** have to publish both tracks on every update:
- **Mobile-only hotfix (e.g. `5.1.1`)**: Bump `versionPatch`, upload only `ResCheck-5.1.1-release.aab` (`501010`) to the **Standard** track. Wear users stay on `5.1.0` (`10501000`). On the next joint release (`5.2.0`), `:wear` jumps cleanly to `10502000`.
- **Wear-only hotfix**: Increment `versionBuild` or `versionPatch` and upload only `ResCheck-wear-<versionName>-release.aab` to the **Wear OS only** track.
- **Never** reuse or decrease a `versionCode` that has already been uploaded to any track.

---

## 4. Common Pitfalls & Troubleshooting

- **`MissingTranslation` build failure during `buildAllRelease` / `bundlePlayStoreRelease`**: Release builds promote `MissingTranslation` from a warning to a hard lint error. Make sure every new string in `core-specs`, `ResCheck`, or `wear` is translated across all 10 supported locales (`values`, `de`, `es-rMX`, `et`, `fil`, `fr`, `hi`, `id`, `it`, `pt-rBR`).
- **Play Console rejects AAB upload with "signed with the wrong key"**: Confirm the `.aab` came from Codemagic (`play-store-release-builds`) rather than a local build signed with `debug.keystore`.
- **Wear OS review rejection blocking store listing edits**: If a Wear OS submission fails Play's Wear quality review, address the rejection (or discard the pending Wear release) before publishing unrelated listing changes.
- **Updating store screenshots**: See [store-listing/README.md](store-listing/README.md) for screenshot specs, Compose preview entry points (`StoreListingPreviews.kt` and `WearStoreListingPreviews.kt`), and formatting scripts.
