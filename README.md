# Fiduciary OS (Android & iOS PWA)

An educational household financial planning, property underwriting, and advisory compliance workspace built in **Kotlin** and **Jetpack Compose** (Material Design 3), ported from the Fiduciary OS monorepo.

## Downloads (Android APK & iOS Installable App)

| Platform | Package / Format | Direct Link | Notes |
|---|---|---|---|
| **Android** | Native `.apk` (API 26+) | [**Download Android APK (Latest)**](https://github.com/marcusdax/Fiduciary-Planning-Melody/releases/latest/download/Fiduciary-Planning-Melody-android.apk) · [SHA-256](https://github.com/marcusdax/Fiduciary-Planning-Melody/releases/latest/download/Fiduciary-Planning-Melody-android.apk.sha256) | Built & published automatically via `.github/workflows/android-apk-release.yml` on pushes to `main` and `v*` tags. |
| **iOS (iPhone / iPad)** | Standalone Installable PWA | [**Open iOS Installable Web App**](https://marcusdax.github.io/Fiduciary-Planning-Melody/) | iOS cannot install `.apk` files; open in **Safari → Share → Add to Home Screen** for an offline-capable standalone app (deployed via `.github/workflows/deploy-ios-pwa.yml`). |

> **Repo setup note:** Enable **Settings → Pages → Source: GitHub Actions** to publish the iOS PWA, and optionally add an `ANDROID_GOOGLE_SERVICES_JSON` repository secret for production Firebase builds (CI falls back to a local placeholder config automatically).

## Features

1. **Ecosystem Portal**: Switchable AUCTUM finish polarities (`Cobalt BGA`, `Machined Chrome`, `Dusk Gunmetal`), surface health tiles, and interactive Capability Value Map with verdict (`Adopt` / `Pilot` / `Defer`) and target-surface filters.
2. **Household Financial Picture**: Live 5-factor Readiness Score, 6 instrument wells (`Net worth`, `Savings rate`, `Retirement readiness`, `Guaranteed floor`, `Life cover`, `Monthly gap`), persistent DataStore inputs, risk posture selector, `Three Movements`, `Tax Window`, `Teach me` & `Show work` drawers with FNV-1a receipt, ranked Next Moves, and unbundled 3-checkbox Handoff Consent flow.
3. **AUCTUM.Insights Studio**: Four seeded real-estate underwriting deals (`Elmwood duplex`, `Cedar Park SFR`, `Sunridge 4-plex`, `Harborview cottage`), `Hold` / `Value-add` / `Short-term` strategies, interactive underwriting sliders, 4 renovation value-engineering levers, 6-factor Deal Score, 10-year Canvas projection chart & breakdown table, 8-run DOE stress test, 5×5 DSCR sensitivity grid, and submarket incentive profiles.
4. **Planning Calculators & Next Steps**: Horizon comparison, Annuity income estimator, Life protection gap estimator, 2024 Federal Tax brackets (`Single` / `Married` / `Head`, 401k, HSA, Roth conversion, NIIT notice), and a 6-stage sequential Next Steps board with separate planning authorization and completion evidence gates.
5. **Advisor Command Center**: `FiduciaryOSGuard` pre-egress PII redaction, education-only claim screening, 10,000-bps additive SHAP attribution + SHA-256 receipt, 6 CRM example households, 250-path Regime Monte Carlo simulator, and deterministic Document Risk Scanner.

## Architecture & Persistence

- **UI Layer**: Jetpack Compose + Material 3 (`MainActivity.kt`, `PortalScreen`, `HouseholdScreen`, `InsightsScreen`, `PlanningScreen`, `AdvisorScreen`, `AuctumComponents`) with adaptive bottom bar (`NavigationBar`) and tablet/expanded side rail (`NavigationRail`).
- **State & Local Persistence**: `FiduciaryViewModel` backed by `HouseholdPreferencesStore` (`androidx.datastore:datastore-preferences`).
- **Domain Engines**: Pure Kotlin deterministic engines (`HouseholdPictureEngine`, `PropertyUnderwritingEngine`, `CalculationsEngine`, `WorkflowEngine`, `AdvisorEngine`) verified with JVM unit tests (`EngineTests.kt`).

## Educational Scope Notice

All calculations, underwriting runs, tax bracket estimates, and scenario outputs are **illustrative educational estimates** based on entered assumptions and example datasets. This application does not connect to live financial accounts, originate loans, execute trades, or provide investment, tax, or legal advice.
