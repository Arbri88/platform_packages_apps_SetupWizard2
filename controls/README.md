# Privacy controls

The Private OS build declares `PrivateOSControls` as a dependency of SetupWizard2. The controls have their own package and process. They use the public Android SDK, with no platform signing privileges, shared UID or setup permissions. Verify inclusion on each target that ships the setup wizard.

The screen reads lock type presence, location availability and connection status when it resumes. It opens an exported system activity for each edit. It never applies a setting. VPN and Private DNS describe the app's default network at the time of the check. They cannot establish whether every app uses a VPN or encrypted DNS.

The sole requested permission, `ACCESS_NETWORK_STATE`, allows reading network status. The app has no Internet permission, analytics, background services or saved history.

## Independent preview

From this directory, use Python 3, JDK 21 in `JAVA_HOME` and the Android SDK in `ANDROID_HOME`, with Android platform 35 and Build Tools 37.0.0 installed.

```sh
python3 tools/preview.py /tmp/private-os-controls-preview.apk
```

Choose an unused output path. The script compiles just the controls and verifies a disposable signature. It uses a separate package, `org.privateos.controls.preview`, and discards the temporary signing key. It does not connect to a phone. Remove any previous preview before testing a new one.

## Acceptance checks

1. Confirm the preview label and the single permission in the APK.
2. On an Android 15 or later test device, launch the preview and tap each row. Verify the system security, location, notification access, installed apps, VPN and network settings screens open. System menu names vary by device.
3. Use Back without making changes. Confirm status refreshes and the original screen remains usable. Remove the test package.
4. On a full development build, verify `org.privateos.controls` appears as a separate application, is unprivileged and works in a secondary profile. This requires the complete platform build.
