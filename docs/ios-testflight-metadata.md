# TestFlight metadata preparation

Current status, 22 October 2026: the owner reports that the first version is published to TestFlight
and works. The owner authorized committing and merging this version into local `main`.

The following records the App Store Connect state checked on 19 October 2026. Its review and tester
counts are historical, not a new check of the published version.

App record `6824657104` exists as **Mirabelle café**, the name chosen by the owner.
Owner-approved upload, Apple processing, group setup and external beta-review submission are complete.
App Store Connect shows **Waiting for Review** for 0.2 (1). French testing instructions and factual
review notes are saved. Internal QA has zero testers/builds and automatic distribution off. Friends
Beta has zero testers and build 0.2 (1), submitted with automatic tester notification off. No public
link, tester invitation or App Store release occurred. The earlier group-creation approval block was
resolved by explicit owner approval; Apple review approval remains pending.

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

**Review notes saved**

The saved notes describe the recipe/cellar/dinner/shopping/cooking scope; sign-in using the supplied
secure reviewer account through the system browser; existing account access; the owner's successful
production-configured simulator sign-in, sample-data and disposable recipe check (5 minutes, 2 servings,
one ingredient); optional Photos/camera and Files actions; and user-initiated AI suggestions.
They explicitly identify this as the first iPhone beta and leave physical-device camera, cellular and
accessibility acceptance for the limited external pilot after beta review. The privacy URL is included.
Credentials remain only in App Store Connect. No account-deletion, payment or complete device-acceptance
claim is made; those checks remain open in the acceptance record.

| App Store Connect field | Status |
| --- | --- |
| App record, verified bundle ID, SKU | Created: Apple ID `6824657104`, name `Mirabelle café`, production bundle `com.mirabelle.app.ios.production`, SKU `mirabelle-ios-production`, French/iOS. Installed display name remains Mirabelle |
| Feedback email | Owner-selected saved value is nonempty and form-valid; contents not read. This differs from the earlier proposed address; the owner's saved choice is preserved |
| Review contact name/email/phone | Owner completed and saved directly; phone presence/field validity verified without recording its value |
| Dedicated reviewer login | Required sign-in checked; username/password present and form-valid, without reading contents. Owner reports production sign-in/sample-data and disposable-recipe check passed; agent observed authenticated Recipes. Never copy credentials to Git/chat/evidence |
| Privacy-policy/support URLs | Saved privacy URL matches `https://mirabelle.cafe/privacy`. Fresh browser check now finds FR/EN policy version/effective date 2026-10-19; local iOS draft remains separate |
| Internal QA group | Created: `60764bd6-feff-4cd5-91a6-4dab2adb2a1f`, zero testers/builds, automatic distribution off |
| External Friends Beta group | Created: `0c2fd378-46b4-4aaf-a64f-5343a635590e`, zero testers, 0.2 (1) Waiting for Review, automatic tester notification off |
| Named invitation list | Not supplied; no invitation authorization |
| Final What to Test / known issues | French build-level instructions saved for 0.2 (1); mirrored below. Device/hosted acceptance remains pending |
| Encryption, age rating and privacy answers | Final packaged-build/account review required |

Do not invite testers until the build is approved, account onboarding is working and the user
explicitly authorizes the concrete recipients. Do not grant friends App Store Connect developer roles.

The owner confirmed that `contact@mirabelle.cafe` is monitored and appropriate for privacy requests
and beta feedback. It is recorded in this local metadata draft. No message was sent.

The French beta description, feedback email, operator review name/email and true “Sign-in required”
setting were prepared in the app-level Test Information form. The owner then completed the phone,
reviewer credentials and privacy URL and saved it. The UI shows **Saved**; required field presence
and validity were checked without reading values. The privacy URL now serves a public FR/EN policy,
version/effective date `2026-10-19`. Its publication occurred outside this task; the local iOS draft
is not the deployed text. Build-level French What to Test is also saved. No beta-review submission
or invitations were authorized by form completion. The owner subsequently explicitly approved group
setup and beta-review submission, now completed; invitations remain unauthorized.

**French What to Test saved for build 0.2 (1)**

Bêta iPhone Mirabelle 0.2 (1)

Utilisez un compte Mirabelle dont l’accès vous a été accordé. Une invitation TestFlight ne crée pas de compte Mirabelle.

À tester :

- Se connecter dans le navigateur, revenir dans l’application puis la rouvrir.
- Créer, modifier et rouvrir une recette jetable ; vérifier la durée, les portions, le clavier et le défilement.
- Choisir une photo, utiliser l’appareil photo, refuser une autorisation et annuler un sélecteur.
- Importer une recette depuis un lien et examiner les suggestions d’IA avant de les appliquer.
- Parcourir la cave et les boissons, préparer un dîner, utiliser la liste de courses et le mode cuisine.
- Exporter vers Fichiers. Ne restaurer une archive que dans le compte de test jetable expressément prévu.
- Vérifier le passage en arrière-plan, le réseau mobile, les textes longs, le français/anglais, le texte agrandi et VoiceOver.
- Lors d’une prochaine mise à jour, vérifier que la connexion, les recettes et les photos sont conservées.

Pour un retour, indiquez le modèle d’iPhone, la version d’iOS, le numéro de build, les étapes et le résultat attendu. Masquez les informations privées dans les captures. Contact : contact@mirabelle.cafe.


**Authorized beta-review submission**

The owner explicitly approved the empty group setup and external beta-review submission using the
saved review information. Internal QA was created with automatic distribution unchecked. Friends
Beta was created empty, then build 0.2 (1) was selected. “Automatically notify testers” was unchecked
before “Submit for Review”. The resulting group page confirms **External Group · 0 Testers · 1 Build**
and **Waiting for Review**. No legal agreement prompt appeared. No friends, individual testers or
public link were added. Saved credentials were not read or copied. Evidence:
`outputs/ios-testflight/testflight-beta-review-result.json` and
`outputs/ios-testflight/screenshots/testflight-0.2-1-waiting-for-review.jpg`.
