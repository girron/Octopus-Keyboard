# Octopus Beta update process

Octopus Beta uses `helium314.keyboard.octopusbeta` and the visible label **Octopus Beta**. Keep `helium314.keyboard.debug` installed. The two keyboards have independent dictionaries, preferences, and private files. Never sign an Octopus26 update with the Beta key.

## Build and verify

- Start from the Beta branch. Increase versionCode above the last shipped build for each new release. Beta 1 uses code 1.
- Run the Octopus Beta unsigned build. Check the source commit, workflow and tests before downloading its unsigned artifact. Compare the unsigned APK SHA-256 with the workflow log.
- Keep the encrypted PKCS12 file and password separate from the source and build runner. They are saved privately as OctopusBeta-Signing.p12 and OctopusBeta-Recovery.txt. Keep a second private backup with the password in a password manager. Never send either file to testers.
- On a trusted host with keytool, OpenSSL and Android SDK build-tools in PATH, run the signing script with the four file paths. The script checks the package, label and certificate, then verifies alignment and signatures.

```bash
bash tools/sign-octopus-beta.sh OctopusBeta-unsigned.apk /secure/OctopusBeta-Signing.p12 /separate/OctopusBeta-Recovery.txt OctopusBeta-1.apk
```

The alias is `octopusbeta`. Required signing certificate SHA-256 is `3dd3f947e8a92830a4a7d788752eb0f91235cef496fe17e002d98e3c22865dd5`. If either file is missing, stop distribution and restore the backup. Do not regenerate it. The test-only signatures from the emulator job are disposable and never distributed.

## Use

Enable Octopus Beta under Android's on-screen keyboards, select it, then expand the toolbar in a GIF-compatible message field. Tap GIF and Add GIFs from phone. Select up to 12 GIFs at a time (8 MB each, 60 saved files total). Reopen GIF to insert one. Long-press to remove a saved copy. The app leaves the original file in place.

The offline build omits Internet permission. Online search requires a separately configured KLIPY client build, integration review and live testing. No provider credentials belong in this repository.
