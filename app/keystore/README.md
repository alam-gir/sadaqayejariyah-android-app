# Release keystore

`release.jks` is the app's real release-signing key (PKCS12, RSA 2048, valid until
2053), generated locally and never committed — it's gitignored, same as
`keystore.properties` at the repo root that holds its passwords.

**This file is irreplaceable.** Google Play ties every update of this app to the
certificate in this keystore. If you lose `release.jks` (or forget its password,
stored in `../../keystore.properties`), there is no way to publish an update to
this app's existing Play Store listing ever again — you'd have to ship it as a
brand-new app, and every existing install would need to uninstall/reinstall.

**Before you do anything else with this project:**
1. Copy `release.jks` and `keystore.properties` somewhere outside this repo —
   a password manager attachment, an encrypted archive, a secrets vault. Losing
   your laptop should not mean losing the ability to update this app.
2. Do not regenerate this file "just to be safe." A new keystore is a *different*
   identity as far as Play Store is concerned — it can't replace this one for an
   app that's already published.

To regenerate from scratch (only for a brand-new app that has never been
published — never for this one, once it's live):
```bash
keytool -genkeypair -v -keystore app/keystore/release.jks \
  -alias sadaqayejariyah -keyalg RSA -keysize 2048 -validity 10000
```
