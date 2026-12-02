# KHP Slip QR Checker

Scan a KBZPay payment-slip QR code with the phone camera, or pick a slip
photo from the gallery, and see what is inside it:

- ငွေလွှဲနံပါတ် (transaction id)
- ငွေလွှဲအချိန် (Myanmar time, 12-hour)
- QR သက်တမ်း ကုန်မည့်ရက်
- ဗားရှင်း

Type the transaction number printed on the slip and the app shows
ကိုက် (match, green) or မကိုက် (mismatch, red) against the QR.

KBZPay receipts use `KPRSC.<base64 JSON>.<signature>`; the JSON holds
`v`, `exp`, `tid`, `ts`, `typ`. Other QR codes show their raw text.

## Build

Pushes to `main` build a release APK in GitHub Actions
(`.github/workflows/build-apk.yml`): unit tests run first (the KPRSC
parser and the real Hein Htet slip QR photo must decode), then
`assembleRelease`. The APK is signed with the committed `debug.keystore`
(same key family as the KHP VPN apps' directly-distributed APKs) so
in-place updates keep working. Never regenerate the keystore.

- Package: `com.khp.qrchecker`
- Version: 1.0 (versionCode 1)
- minSdk 26, targetSdk 34
