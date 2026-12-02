# Google Play Readiness Checklist — البنزين وين؟ (Where Is The Benzene?)

## 1. App Identity & Manifest Audit
- **Application ID**: `com.aistudio.benzene.wibzpk` (`namespace = "com.example"`)
- **App Name**: `البنزين وين؟` (<= 30 chars, clean, no emojis/buzzwords)
- **Permissions declared (`AndroidManifest.xml`)**:
  - `INTERNET` (normal)
  - `ACCESS_NETWORK_STATE` (normal)
  - `POST_NOTIFICATIONS` (runtime requested in `SettingsProfileScreen` / `StationDetailScreen`)
  - Zero prohibited broad storage permissions (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`); ad media picker uses Android Photo Picker (`PickVisualMedia`).
- **SDK Levels (`app/build.gradle.kts`)**: `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36` (meets Google Play API level requirement).

## 2. Payments & Google Play Billing Compliance Review
- **Risk Identified**: Directing users inside a Google Play distributed app to purchase in-app digital credits/wallet balance via an external WhatsApp transfer flow violates Google Play Payments policy for digital in-app access (such as unlocking private chats).
- **Mitigation Implemented in Code**:
  - `BuildConfig.ENABLE_EXTERNAL_WHATSAPP_TOPUP` is set to `false` in `release` (`app/build.gradle.kts`) and `true` in `debug`, combined with `appConfig.whatsappTopupEnabled`.
  - In `release` builds, external WhatsApp top-up buttons in `WalletScreen.kt` and `UnlockPrivateChatDialog` (`StatusComponents.kt`) are disabled and replaced with a Play-compliant notice.
- **Recommended Compliant Monetization Paths for Production Play Store**:
  1. Integrate **Google Play Billing Library (`com.android.billingclient:billing-ktx`)** for consumable wallet credit packs (where supported by local Play Console merchant availability), OR
  2. Offer private inquiry access strictly via earned community contribution points (publishing verified reports) without external off-platform top-up prompts in the Play Store binary.

## 3. Data Safety Matrix (Play Console Declaration Guide)
| Data Type | Collected | Purpose | Shared with 3P | Ephemeral / Encrypted | Deletable |
|---|---|---|---|---|---|
| Name (`displayName`) | Yes | Account management, community attribution | No (shown in-app reports/chat) | TLS + Encrypted at rest | Yes (In-app + Web) |
| Phone number (`phoneNumber`) | Yes | Login, deduplication, optional consented chat share | Only to chat partner upon explicit mutual consent | TLS + Keystore local session | Yes (In-app + Web) |
| Vehicle type (`vehicleType`) | Yes | User account metadata | Admin view only | TLS | Yes |
| User ID (`BW-XXXXXX` & Firebase UID) | Yes | App functionality, ledger integrity | No | TLS | Anonymized in financial ledger if needed |
| Email / Google ID (Optional) | Optional | Optional Google Sign-In / linking | No | TLS | Yes |
| App Activity & User Content (Reports, Chat) | Yes | Core community functionality, moderation | Moderation triage via Firebase AI Logic if flagged | TLS | Account deletion removes profile; reports/ledger anonymized |
| Device / App tokens (FCM Token) | Optional | Fuel alert push notifications | No | TLS | Deleted on account deletion |

- **Account Deletion URL to host from `/docs/account-deletion.html`**: Host via Firebase Hosting or GitHub Pages and enter that HTTPS URL in Play Console -> App content -> Data safety -> Account deletion URL.
- **Privacy Policy URL to host from `/docs/privacy-policy.html`**: Enter HTTPS URL in Play Console -> App content -> Privacy policy.

## 4. Build & Pre-Submission Verification
- **ProGuard / R8 rules (`app/proguard-rules.pro`)**: Configured for `@Keep` data models, Firebase Auth/Firestore/AppCheck/Storage/Messaging, Credential Manager, Media3, and Coroutines.
- **Upload Keystore**: `app/build.gradle.kts` references `KEYSTORE_PATH` env var or `my-upload-key.jks` (`keyAlias = "upload"`). Provide your Google Play upload keystore via environment variables or CI secrets when generating the signed `.aab` (`gradle :app:bundleRelease`).
- **Pre-Launch Tests**: Run closed testing track on Google Play Console with a reviewer test account (or provide a phone+password test credential in Play Console App Access instructions).
