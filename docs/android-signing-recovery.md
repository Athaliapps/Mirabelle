# Android signing key recovery

Mirabelle's private Android releases use the same key for staging and production. Keep it for
all updates: replacing the key prevents an in-place update of existing installations.

## Backup

The current local signing material is outside Git at
`~/.config/mirabelle/android-signing/`:

- `mirabelle-release.jks`: PKCS12 keystore containing the private signing key.
- `keystore-password`: recovery password; it also protects the private-key entry.

Store both files in encrypted storage on another device or a secure password-manager vault.
A second folder on this Mac is not an off-device backup. Preserve the originals. Do not put
these files in Git, release artifacts, chat, logs, or an unencrypted shared folder.

Record the following non-secret identifiers with the backup:

- Alias: `mirabelle-release`
- Certificate SHA-256: `5e6638ef5740b2519b90a737437832e3c77885dd9587c585cba15c84be1f945b`
- Production application ID: `com.mirabelle.app`
- Staging application ID: `com.mirabelle.app.staging`

## Restore and verify

Restore into a private directory on a trusted machine, restrict directory access to the owner,
and restrict both files to owner read/write. Verify the restored copy without printing its password:

```sh
keytool -list -keystore /secure/restored/mirabelle-release.jks \
  -storepass:file /secure/restored/keystore-password
```

Check that the alias and SHA-256 fingerprint match the values above. To verify recoverability,
build a signed APK using the four external signing settings in
[the release checklist](release-checklist.md), then verify it with Android SDK `apksigner verify
--print-certs`. Never generate a replacement key as a recovery shortcut.

Updates must retain the application ID and signing certificate and use a higher versionCode.
Install the update over the existing app; uninstalling discards the device's session. A rollback
uses the corrected older source built with a higher versionCode and the same signing key.

The backup gate requires the owner to confirm that the off-device copy is stored and readable.
The presence of the original keystore on this Mac alone does not satisfy it.
