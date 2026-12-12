<p align="center">
  <img src="docs/images/icon.png" width="96" alt="KP Pay app icon: a crisp with a bite taken out">
</p>

<h1 align="center">KP Pay</h1>

<p align="center">
  <strong>See what's left until payday.</strong><br>
  For iPhone and Android.
</p>

<p align="center">
  <a href="https://aidan-apl.github.io/kp-pay/">Website</a> ·
  <a href="https://github.com/Aidan-APL/kp-pay/releases/download/android-latest/KPPay.apk">Download for Android</a> ·
  <a href="#put-it-on-your-iphone">Install on iPhone</a>
</p>

<p align="center">
  <img src="docs/images/main.png" width="200" alt="Pay period screen: £855 left over until payday, with bills, food and personal payments and their dates">
  &nbsp;
  <img src="docs/images/addpayment.png" width="200" alt="Add a payment screen with Food selected">
  &nbsp;
  <img src="docs/images/months.png" width="200" alt="All pay periods screen listing what was left over each period">
  &nbsp;
  <img src="docs/images/settings.png" width="200" alt="Settings screen with bill reminders and backups">
</p>

<p align="center"><sub>Screenshots use example figures.</sub></p>

An iPhone and Android app that shows your take-home salary, your outgoing payments
(Bills, Food, Personal, Other) and how much you have left over until payday.

Built with SwiftUI. Needs iOS 17 or later. Everything is saved on the phone only.

## Put it on your iPhone

You need a Mac with Xcode (free from the Mac App Store) and a USB cable.

1. Unzip `KPPay.zip` and double-click `KPPay.xcodeproj` to open it in Xcode.
2. In Xcode go to **Settings › Accounts**, click **+** and sign in with your Apple ID
   (a free one is fine).
3. In the left sidebar click the blue **KPPay** project, pick the **KPPay** target,
   then open the **Signing & Capabilities** tab.
   - Tick **Automatically manage signing**.
   - Set **Team** to your name (Personal Team).
   - If Xcode says the bundle identifier isn't available, change
     `com.kppay.app` to something unique, e.g. `com.yourname.kppay`.
4. Plug in your iPhone and unlock it. If asked, tap **Trust This Computer**.
5. Turn on Developer Mode on the iPhone: **Settings › Privacy & Security ›
   Developer Mode**, switch it on and let the phone restart.
6. At the top of Xcode, choose your iPhone as the run destination, then press
   **▶ Run** (⌘R).
7. The first time, the iPhone will block the app. Go to **Settings › General ›
   VPN & Device Management**, tap your Apple ID under Developer App and tap
   **Trust**. Then open KP Pay.

### Good to know

- With a free Apple ID, the app stops opening after **7 days**. Plug in and press
  Run in Xcode again to renew it. Your data is kept.
  With a paid Apple Developer Program membership it lasts a year.
- Uninstalling the app deletes its data.

## Android

There's also an Android version (Android 8 or later) in the `android` folder.

- **Download:** https://github.com/Aidan-APL/kp-pay/releases/download/android-latest/KPPay.apk
  Open it on your Android phone and allow "Install unknown apps" if asked.
- New versions install over the old one and keep your data, because every
  build is signed with the same KP Pay key (stored as the repository secrets
  `KPPAY_KEYSTORE_BASE64` and `KPPAY_KEYSTORE_PASSWORD`).
- GitHub builds a new APK and updates the download whenever the Android code
  changes (Actions › Build APK).

## Using it

KP Pay works in **pay periods**: from one payday to the day before the next,
e.g. 18 Nov – 17 Dec. Payday starts as the 18th; change it by tapping the pencil
on your salary.

- **Pay period** tab: the arrows move a pay period at a time. The top card shows
  what's left over until payday, how much is still to come out, and how many days
  until you're next paid.
- Tap the pencil to set your salary after tax (this period only, or every period
  from now on) and your payday.
- Tap **+** to add a payment: Bills, Food, Personal or Other, the date it comes
  out, and whether it repeats every month or is just for this pay period.
- Each payment shows its date. Ones still to come have a coloured date tag; ones
  that have already gone out are grey.
- Tap any payment to edit or delete it. Changes to a repeating payment apply from
  the pay period you're looking at; earlier periods stay as they were. You can
  also skip a repeating payment for one pay period.
- **All periods** tab: what was left over each pay period and in total for the
  year. Tap one to open it.

- **Settings** (gear on the All periods tab):
  - **Reminders:** bill reminders (the day before or the same day, at a time you
    choose, only for payments over an amount you pick) and a payday reminder.
    KP Pay asks to send notifications the first time you turn one on. Open the
    app every week or two so it can line up the next reminders.
  - **Backup:** the first time, pick a folder for backups. A new "KP Pay" folder
    in iCloud Drive is a good choice. "Back up now" saves a copy there, "Back up
    every week" does it automatically when you open the app (keeping the last 4),
    and "Restore from a backup" loads one back, e.g. after reinstalling.

## Making an IPA to sideload

The IPA this makes is **unsigned**. A sideloading tool such as Sideloadly or
AltStore signs it with your Apple ID when it installs it on your phone. With a
free Apple ID the app still needs refreshing every 7 days (those tools can do it
for you).

### Option A: on a Mac with Xcode

Open Terminal in this folder and run:

    ./build-ipa.sh

The IPA ends up at `build/KPPay.ipa`.

### Option B: no Mac, download it from GitHub

Every time the code changes, GitHub builds a fresh IPA automatically.

1. Sign in to GitHub and open this repository's **Actions** tab.
2. Pick the latest **Build IPA** run with a green tick (or press **Run workflow**
   to start a new one).
3. Download **KPPay-ipa** under Artifacts and unzip it to get `KPPay.ipa`.

### Install it

Open Sideloadly (Windows or Mac), plug in your iPhone, drag in `KPPay.ipa`, enter
your Apple ID and press Start. Then on the iPhone go to
Settings › General › VPN & Device Management and trust your Apple ID.
