# Play Console dashboard – what to enter for Azkara (com.dovgro.azkara)

The things `tools/setup_app.py` cannot set through the API. Tick them off in order.

Facts the answers below rely on: free, Hebrew only, fully offline (no INTERNET permission),
no accounts, no ads, no analytics, no purchases, no user-generated content shared with others.
Photos come from Android's photo picker (no storage/camera permission); the only permission is
POST_NOTIFICATIONS (yahrzeit reminders).

## 1. App content  (https://play.google.com/console/u/0/developers/5684123488687030081/app/4973535121801808497/app-content/overview)

- [ ] **Privacy policy** – https://dovgro.duckdns.org/apps/azkara/privacy-policy.html
- [ ] **App access** – "All functionality is available without special access" (no login).
- [ ] **Ads** – "No, my app does not contain ads".
- [ ] **Content rating** (IARC questionnaire)
  - Email: dovgro-developer@gmail.com
  - Category: **Reference, News, or Educational** (or "Utility" if that is all that is offered)
  - Violence, sexual content, profanity, controlled substances, gambling: **No** to all
  - Users can interact / exchange content: **No** (sharing a card is handed to Android's share sheet)
  - Shares user location: **No**; digital purchases: **No**; unrestricted web access: **No**
  - Expected result: everyone / 3+
- [ ] **Target audience and content** – age groups: **18 and over** (simplest; avoids the Families policy).
      Appeals to children: **No**.
- [ ] **Data safety**
  - Collect or share any required user data types: **No**
  - (Then the form needs no data types, encryption or deletion answers.) Preview should read
    "No data collected / No data shared".
  - Note: Android's automatic cloud backup is controlled by the system, not by the app, and
    does not count as the app collecting data.
- [ ] **Advertising ID** – "No, my app does not use advertising ID".
- [ ] **Government apps** – No.
- [ ] **Financial features** – "My app doesn't provide any financial features".
- [ ] **Health** – "My app does not have any health features".
- [ ] **News apps** – "My app is not a news app". (Also COVID-19 contact tracing/status: No.)

## 2. Store settings and main store listing  (https://play.google.com/console/u/0/developers/5684123488687030081/app/4973535121801808497/main-store-listing)

- [ ] **App category** – Application; category **Books & Reference** (tags: optional, e.g. Religion, Reference).
- [ ] **Contact details** – email dovgro-developer@gmail.com; website https://dovgro.duckdns.org/apps/azkara/; phone: optional.
- [ ] **Listing** (uploaded by setup_app; check it under language Hebrew `iw-IL`):
      title, short and full description, icon 512x512, feature graphic 1024x500, 5 phone screenshots.
      The Console also created an `en-US` listing titled "אזכרה" – either translate it or delete that language.

## 3. Pricing and availability

- [ ] **App is free** (Monetize > Products > App pricing). A free app can never be made paid later.
- [ ] No in-app products, no subscriptions.
- [ ] **Countries / regions** – choose where the app is available (per track for testing tracks).

## 4. Release

- Release name: `1 (1.0)`, release notes: copy from `play/release-notes.md`
  (use the tags `<iw-IL>` for Hebrew and `<en-US>`; the Console rejects `he-IL`).
- Internal testing already has release 1.0 (versionCode 1). Closed testing (`alpha`) has a draft.
- For a closed track: **Testing > Closed testing > Testers** – add an email list or a Google Group
  and **Countries/regions**; copy the **opt-in link** and send it to the testers.
- Personal developer accounts: closed testing may need 12+ testers opted in for 14 days before
  you can apply for production access (confirm the current rule in the Console).
- Then **Send changes for review** (Publishing overview).

## 5. Before every later release

- Raise `versionCode` (and `versionName`) in `app/build.gradle.kts`.
- `tools/setup_app.py <console-url> --track <track>` (add `--draft` while the app is still a draft app).
