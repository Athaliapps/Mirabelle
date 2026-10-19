# TestFlight metadata preparation

Draft only. No app record, build upload, group, review submission or tester invitation is claimed.
The owner must provide the missing contacts/account access before these fields are submitted.

**Beta description (English)**

Mirabelle brings recipes, your cellar, dinner planning, cooking and shopping together on iPhone.
Sign in with your Mirabelle account to use the same hosted data across your devices. This private
beta tests the existing shared interface and new iPhone browser sign-in, photos and Files integration.

**Description de la bêta (français)**

Mirabelle réunit vos recettes, votre cave, vos repas, la cuisine guidée et votre liste de courses sur
iPhone. Connectez-vous à votre compte Mirabelle pour retrouver vos données. Cette bêta privée permet
de tester la connexion, les photos et les archives dans Fichiers sur iPhone.

**What to Test**

- Install, sign in through the system browser and reopen the app without signing in again.
- Create/edit a recipe, attach a camera/library photo, import a recipe URL and review AI suggestions.
- Open cellar/drinks, plan a dinner, add its ingredients to shopping and start cooking.
- Test keyboards, back navigation, long text, French/English, larger text and VoiceOver.
- Export to Files and cancel archive selection. Restore only into your specifically designated disposable test account.
- Update over the previous beta and verify your account, recipes and private photos remain available.
- Send TestFlight feedback with the build number, iPhone/iOS version, steps and expected result.

**Review notes to complete**

The app uses browser authorization code + S256 PKCE. The callback returns to the app. Credentials and
session rotation are stored in device-only Keychain. A working reviewer account with an active tenant
and representative recipes/photos must be supplied in the secure review fields. Describe the exact
account invitation, verification, entitlement and deletion path after it has passed device acceptance.
No in-app purchase or subscription claim is made here; review the actual account portal behavior and
applicable Apple rules before submitting. AI actions send user-requested content through Mirabelle's
backend to the configured provider; describe the real processing in the privacy information.

| App Store Connect field | Status |
| --- | --- |
| App record, verified bundle ID, SKU | Owner account access required |
| Feedback email | Owner input required; do not invent an address |
| Review contact name/email/phone | Owner input required |
| Dedicated reviewer login | Provision and verify; keep out of Git/chat logs |
| Privacy-policy/support URLs | Browser verification: `https://mirabelle.cafe/privacy` displays an unpublished-page notice. A usable published policy is still required before external release |
| Internal owner group | Not created |
| External Friends Beta group | Not created |
| Named invitation list | Not supplied; no invitation authorization |
| Final What to Test / known issues | Update from actual acceptance evidence |
| Encryption, age rating and privacy answers | Final packaged-build/account review required |

Do not invite testers until the build is approved, account onboarding is working and the user
explicitly authorizes the concrete recipients. Do not grant friends App Store Connect developer roles.

The production privacy-page footer lists `contact@mirabelle.cafe` as its public contact. Confirm that
this mailbox is monitored and appropriate for beta feedback before entering it in App Store Connect. No message was sent.
