# Cellprobe

[Русская версия](README.ru.md)

Cellprobe is an Android app that watches network censorship in Russia.
In the background it checks a few sets of resources, tells which mode
the network is in right now (standard blocking, VLESS blocked, whitelist
mode, captive portal, no connectivity…) and offers the unblocking tool
that suits it: your VPN client, an I2P client, an olcRTC client, or the
provider account page when the connection needs paying for.

It works on mobile networks and on Wi-Fi alike, and it stays quiet: a
new status is confirmed by a recheck before you hear about it, a
flapping network gets one "Unstable network" notification instead of a
dozen, and only a stricter status alerts loudly.

The 0.1 releases are the first ones (MVP). Android 7.0 or newer.

## Installing

Download `app-github-release.apk` from
[Releases](https://github.com/s0me0ne-25/cellprobe/releases) and check
it against the SHA-256 published next to it:

```
sha256sum app-github-release.apk
```

Then open the file on the phone and allow installing from that source.
Cellprobe is not on Google Play and never will be; F-Droid is planned.

Each release also has `app-fdroid-release.apk`: the same app without
the self-updater (when it arrives), exactly as F-Droid builds it. F-Droid
rebuilds it from the source, checks that the result is identical and
publishes our APK with our signature. Both builds are signed with the
same key, so they update each other without reinstalling.

### Installing from 2027: the advanced flow

Google has started requiring Android app developers to verify their
identity with it: since 30 September 2026 in Brazil, Indonesia,
Singapore and Thailand, and worldwide from 2027. The developer of
Cellprobe does not verify: it would mean giving up anonymity. Apps from
unverified developers can still be installed with the one-time
"advanced flow" (Google rolls it out gradually, so the wording on your
phone may differ):

1. Turn on Developer options: Settings → About phone → tap "Build
   number" seven times.
2. In Settings → System → Developer options, turn on "Allow apps from
   unverified developers" and confirm.
3. Wait the one-time 24 hours; the phone may ask you to restart it and
   to confirm with your fingerprint, face or PIN.
4. Choose to allow such apps for 7 days or indefinitely, and install
   the APK; the warning has an "Install anyway" button.

Keep the setting on: once it is off, an installed app from an
unverified developer can no longer be updated. Developer options
themselves can be turned off again. Installing with `adb install` does
not need the advanced flow.

### Moving to another phone or another build

Settings → Configuration → Export and import puts the whole
configuration (lists, VLESS inbounds, unblocking apps, monitoring,
theme) into one text: copy it or save it to a file, then import it on
the other phone. The same helps when moving from a build signed with
another key, such as one you built yourself: Android does not let one
update the other, so export, uninstall, install the other build and
import. The text contains the addresses of your servers: keep it to
yourself.

## First steps

- **Lists.** The resources Cellprobe checks come with presets; they can
  be edited in the settings. Add your own servers as VLESS inbounds to
  see whether they are reachable, and your provider account pages, so
  that "Pay for your connection" can be told apart.
- **Unblocking apps.** Choose your VPN client, I2P client and olcRTC
  client: the main screen and the notifications open them for the
  status that needs them.
- **Background monitoring.** Turn it on in the settings; Cellprobe then
  asks for notifications, for running without battery restrictions and
  for exact alarms, each after an explanation.

## Exclude Cellprobe from your VPN

Cellprobe must see the network as it is. If its traffic goes through
your VPN, every check passes and the status is "Free internet". Exclude
Cellprobe in your VPN client: most clients call it per-app proxy or
split tunneling. For example:

- **v2rayNG:** Settings → Per-app proxy: turn it on, choose Bypass mode
  and tick Cellprobe.
- **WireGuard, AmneziaWG:** edit the tunnel → Excluded applications →
  Cellprobe.

If your client proxies only the apps you selected, simply do not select
Cellprobe.

## Keep monitoring alive

Many firmwares stop apps in the background despite everything:

- **All phones:** let Cellprobe run without battery restrictions (the
  monitoring onboarding asks for it).
- **Xiaomi, Redmi, POCO (MIUI, HyperOS):** "clear memory" in the recent
  apps stops Cellprobe even then. Lock it in the recent apps (long-press
  its card → lock): then neither clearing memory nor swiping it away
  stops it. Also turn on autostart for Cellprobe (Security →
  Permissions → Autostart): then stopped monitoring comes back by itself
  for the next check. Cellprobe reminds you of both under the
  monitoring switch.
- **Samsung:** Settings → Battery → Background usage limits → Never
  sleeping apps → add Cellprobe.
- **Other brands:** see [Don't kill my app!](https://dontkillmyapp.com).

## Privacy

Cellprobe sends nothing anywhere except the checks of the resources in
its lists. There is no analytics and no crash reporting. The log and the
settings stay on the phone and are excluded from backups. VLESS links,
UUIDs and keys are not stored: only the address, the server name, the
fingerprint and your label of each inbound.

## Building

Requirements: JDK 17 or newer (Android Studio's bundled JBR works),
Android SDK with platform 37.

```
./gradlew :core:test :app:testFdroidDebugUnitTest
./gradlew assembleFdroidDebug
```

Two flavors: `fdroid` and `github`. For now they differ only in name;
the self-updater will go to `github`.

Release builds are reproducible: the same commit gives the same unsigned
APK byte for byte, whatever the JDK version (17 and 21 are checked) or
the path of the checkout. Things that do break it:

- a JDK whose `java.util.zip` uses a zlib other than the classic one
  (zlib-ng, for example) compresses differently. Android Studio's JBR,
  Temurin and Debian's OpenJDK are fine;
- CRLF line endings in files that go into the APK as they are, such as
  `res/raw`: `.gitattributes` checks everything out with LF, Windows
  too;
- the ART baseline profile, which AGP builds non-deterministically: its
  tasks are turned off in `app/build.gradle.kts`.

### Releasing

The release key is kept offline and never reaches CI. To sign release
builds, put a `keystore.properties` next to `settings.gradle.kts` (it is
in `.gitignore`):

```
storeFile=/path/to/release.jks
keyAlias=…
```

Without it release builds come out unsigned, the way F-Droid builds
them. The password of the PKCS12 keystore (one for the store and the
key) is not kept on disk: it is typed in before each release build and
passed in `CELLPROBE_KEYSTORE_PASSWORD`. Then:

```
read -rs -p "Keystore password: " CELLPROBE_KEYSTORE_PASSWORD; echo
export CELLPROBE_KEYSTORE_PASSWORD
./gradlew clean assembleGithubRelease assembleFdroidRelease
unset CELLPROBE_KEYSTORE_PASSWORD
cd app/build/outputs/apk
for f in github fdroid; do
  (cd $f/release && apksigner verify --print-certs app-$f-release.apk &&
    sha256sum app-$f-release.apk > app-$f-release.apk.sha256)
done
gh release create v0.1.1 */release/app-*-release.apk */release/app-*-release.apk.sha256
```

F-Droid's recipe takes `app-fdroid-release.apk` of the release tagged
`v<versionName>`: keep that file name. The store listing lives in
`fastlane/metadata/android`; each `versionCode` gets a changelog there.

Versions follow SemVer; `versionCode = MAJOR * 10000 + MINOR * 100 + PATCH`.

## License

[GNU General Public License v3.0 or later](LICENSE).
