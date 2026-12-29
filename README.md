# TextCtrl

**Texts and picture messages, private and Google-free.**

[![Latest release](https://img.shields.io/github/v/release/VoidedKN0X/TextCtrl?label=download)](https://github.com/VoidedKN0X/TextCtrl/releases/latest) ![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE) ![Telemetry-free](https://img.shields.io/badge/telemetry-none-brightgreen) ![No internet access](https://img.shields.io/badge/internet-none-brightgreen) [![Sponsor](https://img.shields.io/badge/sponsor-GitHub-ea4aaa?logo=githubsponsors&logoColor=white)](https://github.com/sponsors/VoidedKN0X)

TextCtrl is an SMS and MMS app for Android. It works like any other texting app (it becomes your phone's SMS app) but has no internet access, no tracking and nothing from Google.

Part of the [Ctrl series](#the-ctrl-series) by VKNXWorks.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/VoidedKN0X/TextCtrl"><img src=".github/assets/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a> <a href="https://voidedkn0x.github.io/CtrlF-Droid/"><img src=".github/assets/badge_ctrlf-droid.png" alt="Get it from our F-Droid repo" height="80"></a>

## Screenshots

<p>
<img src=".github/assets/screenshots/1-chats.png" width="200" alt="Chats">
<img src=".github/assets/screenshots/2-chat.png" width="200" alt="Chat">
<img src=".github/assets/screenshots/3-group-chat.png" width="200" alt="Group chat">
<img src=".github/assets/screenshots/4-search.png" width="200" alt="Search">
</p>

## Features

- **Texts (SMS) and picture messages (MMS)**, sent and received like in any texting app
- **Instant**: new messages arrive the moment your phone receives them (see [How messages arrive](#how-messages-arrive))
- **Group chats** as one group picture message, so everyone sees the replies (or separate texts, if you prefer)
- **Pictures, videos and files**: attach up to 5, pictures are shrunk to fit your carrier's limit; view pictures full screen, save them to your phone or share them
- **Contact cards**: send a contact from your phone's contacts, and see received ones as a card with **Add to contacts**
- **Scheduled messages**: hold the send button to send later, even if the phone restarts in between
- **Undo send**: a few seconds to take a message back before it goes out
- **Reactions** (👍 ❤️ 😂 …) that work with iPhones and Google Messages over plain SMS, shown as badges on the message
- **Copy one-time codes** straight from the message or its notification
- **Notifications** with **Reply** and **Mark as read**, per-chat **mute** and **sound**, and a choice of what they show (on the lock screen, Reply and Copy code ask you to unlock the phone first)
- **Pin, archive, mute, hide, block and delete** chats; **mark as read or unread**; select several at once
- **Swipe actions** you choose for left and right in the chat list, with **Undo** for archive, delete and block
- **Filters** for unread chats and **unknown senders** (numbers not in your contacts)
- **Spam filter with your own rules**: catch texts by words, patterns (regex, in a safe form with a time limit), number prefixes, exact numbers or sender names, short numbers, senders with a name instead of a number (alphanumeric sender IDs) or numbers not in your contacts. Each rule moves the message silently to the **Spam** folder, also **blocks the sender**, or just keeps it quiet. A rule never deletes a message; restore or delete them yourself from Spam. Optional quiet **summary notification** of what was filtered
- **Hidden chats** behind a PIN of their own (see [Hidden chats](#hidden-chats))
- **Search** all your messages, one person's, or inside a chat, on the phone
- **Delete old messages** automatically, for everything or per chat, and (only if you turn it on) **one-time codes after a day**
- **Starred messages**: star a message to find it back under your profile picture; starred messages are never deleted automatically
- **A warning before opening links** in texts from numbers that aren't in your contacts, showing where the link really goes
- **Send without accents** (optional), so a long text fits 160 characters per SMS instead of 70
- **Signature** under your texts and **templates** for replies you write often
- **Export one chat** as a readable text file
- **Encrypted backup and restore** to a file you keep (see [Backup and restore](#backup-and-restore))
- **Export and import your settings** as a file, with your signature and templates
- **Import and export SMS Backup & Restore XML files**, to move messages to and from other SMS apps
- **Dual SIM**: pick the SIM per chat, and a default for new chats
- **Delivery reports** (optional), **retry** for messages that didn't go out, and a counter for long texts
- **Blocked numbers** using Android's own block list, shared with your phone app (CallCtrl or any other)
- **Import and export** your filter rules and blocked numbers as a **JSON or CSV** file
- **Drafts** kept per chat
- **"Text this number"** from your dialer, contacts and links, **share to TextCtrl** from any app, and **reply with a message** when you decline a call
- **App lock** with its own PIN and optional fingerprint unlock; drafts stay encrypted while the app is locked (see [App lock](#app-lock))
- **Hide in screenshots** and **Hide in recent apps**, two separate switches, on their own or with the app lock
- The **Ctrl Tonal** look shared by every Ctrl app: **dark and light** modes that follow your phone's setting, your phone's own fonts, with your own **bubble colour** (also one **per chat**) and **text size**
- **Short vibrations** when you switch tabs, flip a switch or type your PIN; a firmer one when you hold a chat and after a wrong PIN. They are Android's own touch feedback, which has its setting in Android
- **Tablets and foldables**: chat list and chat side by side
- **English, Dutch, French and German**, following your phone's language (Android's per-app language setting lists them too)

## How messages arrive

There's no push service involved, and none is needed. Texts don't come over the internet: they arrive over the mobile network, and Android hands every incoming text straight to the phone's SMS app the moment it's received. Picture messages work the same way: the network sends a short notice, Android hands it to the SMS app, and Android's own MMS service fetches the picture over mobile data.

So TextCtrl gets your messages instantly without Google, without ntfy or any other server, and without even having internet access itself. It doesn't run in the background or use battery waiting for messages; Android wakes it when one arrives.

## Requirements

- Android 15 or newer, on a 64-bit ARM phone (nearly every phone from the last several years)
- A SIM that can send texts. Picture messages need mobile data to be on.
- **Google-free and de-Googled:** no Google Play services, Firebase or other Google services, and the app never contacts Google. It works the same on de-Googled phones (GrapheneOS, CalyxOS, /e/OS, LineageOS without Google apps).

## Install

1. Download the latest `.apk` file from the [Releases page](https://github.com/VoidedKN0X/TextCtrl/releases/latest).
2. Open it on your phone. Android may ask you to allow installing apps from your browser or file manager.
3. Updates install over the old version. Your settings are kept.

**Automatic updates:** on your phone, tap one of the buttons below.

- **Obtainium:** install [Obtainium](https://github.com/ImranR98/Obtainium) first. The button adds TextCtrl and installs every new release for you.
- **F-Droid:** adds the [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) to F-Droid, Droid-ify or Neo Store, with every Ctrl app and automatic updates.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/VoidedKN0X/TextCtrl"><img src=".github/assets/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a> <a href="https://voidedkn0x.github.io/CtrlF-Droid/"><img src=".github/assets/badge_ctrlf-droid.png" alt="Get it from our F-Droid repo" height="80"></a>

If the Obtainium button doesn't open the app, add `https://github.com/VoidedKN0X/TextCtrl` in Obtainium by hand.

### Check a download

- **Checksum:** the APK's SHA-256 is listed in each release's notes. Compare it with `sha256sum TextCtrl-v*.apk`.
- **Built by this repo:** every release APK has a signed build provenance attestation. With the [GitHub CLI](https://cli.github.com), `gh attestation verify TextCtrl-v0.6.7.apk -R VoidedKN0X/TextCtrl` proves it was built by this repo's workflow from the tagged commit.
- **Signing key:** every release is signed with the same release key. The key is kept away from the build: one job builds the APK without any secrets, and a separate job that runs no code from this repo signs it and checks the signature against this fingerprint. Its SHA-256 certificate fingerprint is:

  ```
  CF:93:CF:96:08:49:56:90:F2:FC:82:58:86:6D:A0:89:1C:8C:CA:63:D7:5A:DC:AD:86:7B:20:92:57:F3:94:B3
  ```

  Android refuses to install an update signed with a different key. Advanced users can compare it with [AppVerifier](https://github.com/soupslurpr/AppVerifier).

## Getting started

1. Open TextCtrl and tap **Make it my SMS app**. Android asks you to confirm; choose TextCtrl. Only your SMS app receives texts, so this is needed.
2. Allow contacts, notifications and phone access, or tap **Not now**. All three are optional and stay on the phone.
3. Your existing texts are already there: every SMS app shares Android's message store.

Settings, your SIMs, blocked numbers and About are behind the profile picture at the top right.

## Tips and troubleshooting

- **Picture messages don't send or arrive:** turn mobile data on (even on Wi-Fi, MMS goes over the mobile network) and check your carrier's MMS settings (APN) in Android's settings.
- **"Picture message, tap to fetch it":** fetching failed or **Fetch picture messages automatically** is off. Tap it to fetch it now.
- **"Not sent":** tap the message to try again. A notification tells you when a message fails while you're elsewhere.
- **Another app became your SMS app:** TextCtrl shows a screen to make it your SMS app again. Texts received in the meantime are in the shared message store, so you'll see them.
- **A long text costs several SMS:** one accent that isn't in the mobile network's basic alphabet (ë, ê, ç, a curly quote) makes a text go out 70 characters at a time instead of 160. Turn on **Send without accents** in Settings and TextCtrl swaps them for plain characters when sending. Emoji can't be swapped, so a text with an emoji still goes out the long way.
- **Group chats:** with **Group texts as picture messages** on (the default), a message to several people goes out as one group message and replies show up in the same chat. Turn it off to send everyone their own text.

## Hidden chats

Open a chat's menu and tap **Hide chat**. The first time, you choose a PIN for hidden chats (separate from the app lock). Hidden chats:

- stay out of Chats, Archived and Search;
- still notify you, but never with a name or message text;
- open under your profile picture › **Hidden chats**, after the PIN, and close again as soon as you leave TextCtrl.

Which chats are hidden is stored encrypted with a key in the phone's secure hardware. The messages themselves stay in Android's message store, so other SMS apps on the phone can still see them. Forgot the PIN? Confirm with your phone's screen lock and the hidden chats come back to Chats.

## Backup and restore

Under your profile picture › **Backup and restore**, TextCtrl saves every text and picture message (with their pictures and files) to one `.tcbak` file, wherever you choose: the phone, a USB stick, your computer or any storage app. Restore it on a new phone the same way; messages that are already there aren't added twice.

The file is encrypted with a password you choose (at least 8 characters): AES-256-GCM with a key made from the password with PBKDF2 (600,000 rounds), in chunks that can't be changed, reordered or cut off unnoticed. Without the password nobody can open it, and it can't be recovered, so write it down.

**Coming from or going to another SMS app?** The same screen imports and exports the XML files of SMS Backup & Restore, which many SMS apps and backup tools understand. Importing skips messages that are already on the phone. These XML files aren't encrypted (other apps couldn't read them otherwise), so TextCtrl asks before exporting one.

## App lock

Turn it on under your profile picture › **Settings > Privacy and security > App lock**. It's off until you turn it on.

- **Its own app PIN** of at least 6 digits, separate from your phone's screen lock. Very obvious PINs such as 111111 or 123456 are refused.
- **Unlock with fingerprint** (optional) only accepts strong biometrics, such as the fingerprint sensor, checked by the phone's secure hardware. Face unlock that only uses the camera isn't accepted. Turning it on asks for your app PIN first. The PIN is still needed after the phone restarts and at least every 72 hours, and adding a new fingerprint to the phone turns fingerprint unlock off until you turn it on again.
- **Your drafts are encrypted with the PIN while TextCtrl is locked.** The key only exists in memory while the app is unlocked and is wiped the moment it locks. The PIN itself is never stored: it's stretched with 600,000 rounds of PBKDF2 and mixed with a key held in the phone's secure hardware, so a copy of the app's files isn't enough to guess it on a computer.
- **Wrong PINs:** after 5 tries you wait 30 seconds, doubling up to 15 minutes. Restarting the app or the phone, or changing the clock, doesn't skip the wait.
- **Lock again:** as soon as you leave the app (the default), after 1, 5 or 15 minutes or 1 hour away, or only when the app restarts. Picking pictures or files, sharing and opening an attachment don't count as leaving, unless you stay away for more than 5 minutes.
- **Change app PIN** asks for your current PIN first, and turning the app lock off asks for the PIN too.
- **Forgot your PIN?** It can't be recovered. The lock screen lets you reset the app lock after confirming it's you with your phone's own screen lock (its PIN, pattern or password, or a strong biometric like fingerprint; camera face unlock doesn't count); drafts encrypted with the old PIN are deleted, your messages stay.
- **With the app lock on**, the recent-apps screen always shows a blank card, and chats aren't added to Android's conversation shortcuts, so names don't show in the launcher or share sheet.
- **What it protects:** TextCtrl's own screens and drafts. Your texts live in Android's message store, like with every SMS app, so the lock doesn't encrypt them; your phone's own encryption and screen lock do.

Two more switches in the same section work with or without the app lock, and are both off until you turn them on:

- **Hide in screenshots**: screenshots and screen recordings show a blank screen (and so does the recent-apps view).
- **Hide in recent apps**: the recent-apps view shows a blank card instead of TextCtrl. Screenshots still work.

The lock and PIN screens are always kept out of screenshots and recordings, whatever these switches say.

## Permissions

| Permission | What TextCtrl uses it for |
| --- | --- |
| Send texts (`SEND_SMS`) | Sending your texts. Granted by Android when you make TextCtrl your SMS app. |
| Receive texts (`RECEIVE_SMS`), read texts (`READ_SMS`) | Receiving new texts and showing your conversations from Android's message store. Granted with the SMS app role. |
| Receive picture messages (`RECEIVE_MMS`, `RECEIVE_WAP_PUSH`) | The notice from your carrier that a picture message is waiting, so Android's MMS service can fetch it. Granted with the SMS app role. |
| Contacts (`READ_CONTACTS`) | Names and pictures of your contacts, read on the phone only. Optional. |
| Phone (`READ_PHONE_STATE`, `READ_PHONE_NUMBERS`) | Which SIMs you have, so you can pick one per chat, and your own numbers, so a group picture message doesn't list you twice. Optional. |
| Notifications (`POST_NOTIFICATIONS`) | Notifications for new messages and messages that failed to send. |
| Exact alarms (`USE_EXACT_ALARM`) | Sending scheduled messages and undo-send messages at the exact time you picked. |
| Run at startup (`RECEIVE_BOOT_COMPLETED`) | Setting the alarms for scheduled messages and auto-delete again after the phone restarts. |
| Fingerprint (`USE_BIOMETRIC`) | Unlocking the app lock with your fingerprint, if you turn that on. |
| Hide other apps' floating windows (`HIDE_OVERLAY_WINDOWS`) | Hide other apps' floating windows over the PIN screen: while the lock, PIN, backup password or a "can't be undone" question shows, no chat head or overlay can sit on top of it. Granted at install, no prompt; overlays work as usual everywhere else. |
| `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | An internal permission only TextCtrl itself holds (added by AndroidX), so other apps can't send to its private receivers. |

That's the full list. TextCtrl has **no internet or network permission** (the build checks this on every release), and no access to your location, camera, microphone or files beyond the ones you pick.

**One chat as text.** In a chat, the menu (⋮) › **Export chat** writes that chat to a `.txt` file: every message with its time and who wrote it. Pictures and files are named, not included. The file isn't encrypted.

**Settings file.** The same Backup screen exports TextCtrl's settings, your signature and your templates to a readable `.json` file and imports them again. Before anything changes you see the list of what the file would change. It never holds messages, the app lock or its PIN, the hidden chats, the auto-delete choices, the SIM for new chats or anything set per chat. An import can't turn off **Hide in screenshots**, **Hide in recent apps** or the link warning, and can't make notifications show more.

## Privacy

**Telemetry-free.** TextCtrl has no analytics, crash reporting, usage stats or tracking of any kind.

- **No internet access at all.** TextCtrl doesn't have Android's internet permission, so it can't contact any server, not even by mistake. Texts go out over the mobile network to the people you write to. Picture messages are sent and fetched by Android's own MMS service, with your carrier.
- **Your messages** stay in Android's message store on your phone, the same place every SMS app uses. TextCtrl keeps only your settings, drafts and which chats are pinned, archived or muted. Drafts are stored encrypted: with the app lock's PIN while the lock is on, and otherwise with a key kept in the phone's secure hardware, so a copy of TextCtrl's files doesn't show them (this doesn't protect against someone using the unlocked app).
- **Contacts** are only read on the phone, to show names and pictures. Nothing about them is stored by TextCtrl or sent anywhere.
- **Pictures you send** are shrunk and re-saved before sending, which also removes their location and camera details.
- **Notifications** show what you choose under **Notification content**: name and message, name only, or just "New message". The lock screen shows "New message" unless Android is set to show everything there. Android's suggested replies are turned off, so the system doesn't read your messages to make them.
- **Copied text** is marked as sensitive: Android's clipboard preview and keyboards with a clipboard history don't show or keep it.
- **Links** in messages open in your browser only when you tap them; TextCtrl doesn't load link previews. For a text from a number that isn't in your contacts it first shows where the link goes and warns about look-alike addresses (worked out on the phone; nothing is looked up). You can turn that off under **Ask before opening links from unknown senders**.
- **One-time codes** are only deleted automatically if you turn on **Delete one-time codes after a day** (it is off unless you do). Codes are recognised on the phone by their wording.
- **Signature and templates** are stored encrypted with a key in the phone's secure hardware. **Starred messages** and a chat's own bubble colour are kept as a list of which messages and chats, not their text.
- **Scheduled messages** are stored encrypted with a key in the phone's secure hardware until they go out, and are sent with Android's own alarms.
- **Unknown senders** and your **spam filters** are worked out on the phone from your contacts and your own rules; there's no spam database or service. The rules are stored encrypted with a key in the phone's secure hardware. A rules export (JSON or CSV) is a plain file that holds your rules and blocked numbers, written only where you choose with the system file picker.
- **Reactions** are ordinary texts, the same format iPhones and Google Messages use with SMS phones; no RCS or Google services.
- **Links:** **Support TextCtrl**, **Report a bug** and the source and licence rows in About open github.com or gnu.org in your browser when you tap them. TextCtrl itself can't contact them.
- **Google-free:** no Google Play services, Firebase or other Google code, and nothing is sent to Google.
- **No automatic backups:** Android doesn't back up TextCtrl's own data or move it to a new phone. Make an encrypted backup yourself under **Backup and restore**.

## Security

Found a security problem? Please don't open a public issue: [report it privately](https://github.com/VoidedKN0X/TextCtrl/security/advisories/new). [SECURITY.md](SECURITY.md) says what counts, which versions get fixes and how releases are built and protected.

## Build from source

You need [Android Studio](https://developer.android.com/studio), or JDK 17 and the Android SDK.

1. Clone the repo:
   ```bash
   git clone https://github.com/VoidedKN0X/TextCtrl.git
   cd TextCtrl
   ```
2. Build the app:
   ```bash
   ./gradlew assembleDebug
   ```
   On Windows, use `gradlew.bat assembleDebug`.
3. The APK is in `app/build/outputs/apk/debug/`. Copy it to your phone and install it.

Or open the folder in Android Studio and press **Run** with your phone connected.

**Dependency verification:** Gradle checks every library and plugin it downloads against the SHA-256 checksums in `gradle/verification-metadata.xml` and refuses anything that doesn't match. When you add or update a dependency or plugin, run the **Dependency verification metadata** workflow (Actions tab, *Run workflow*), copy the file from its log (between the BEGIN/END markers, gzipped and base64-encoded), check the diff and commit it in the same push.

## Support the project

TextCtrl is free and open source. If it's useful to you, tap **Support TextCtrl** under **About** on the You page (tap your profile picture) to sponsor development on [GitHub Sponsors](https://github.com/sponsors/VoidedKN0X). Found a problem or have an idea? Tap **Report a bug** in the same section, or [open an issue](https://github.com/VoidedKN0X/TextCtrl/issues). Starring the repo helps too.

Found a security problem? Please don't open a public issue; see [SECURITY.md](SECURITY.md).

## The Ctrl series

Native apps for self-hosted services and everyday tools, all with the same design. Most of them exist for Android and for Linux phones (postmarketOS / Phosh). The Android apps install from their Releases page or the [CtrlF-Droid](https://github.com/VoidedKN0X/CtrlF-Droid) F-Droid repo, the Linux apps with apk from the [Ctrl apk repository](https://github.com/VoidedKN0X/ctrl-apk).

| App | What it's for | Android | Linux |
| --- | --- | --- | --- |
| AdCtrl | Control your AdGuard Home DNS server | [AdCtrl](https://github.com/VoidedKN0X/AdCtrl) | [AdCtrl-Linux](https://github.com/VoidedKN0X/AdCtrl-Linux) |
| ArrCtrl | Radarr, Sonarr, Prowlarr, Bazarr, qBittorrent, autobrr and Cleanuparr in one app | [ArrCtrl](https://github.com/VoidedKN0X/ArrCtrl) | [ArrCtrl-Linux](https://github.com/VoidedKN0X/ArrCtrl-Linux) |
| AskCtrl | Chat with Claude, OpenAI and your own AI servers, with your own keys | [AskCtrl](https://github.com/VoidedKN0X/AskCtrl) | [AskCtrl-Linux](https://github.com/VoidedKN0X/AskCtrl-Linux) |
| AuthCtrl | Offline two-factor authenticator with an encrypted vault | [AuthCtrl](https://github.com/VoidedKN0X/AuthCtrl) | [AuthCtrl-Linux](https://github.com/VoidedKN0X/AuthCtrl-Linux) |
| BeamCtrl | TV remote for phones with an IR blaster | [BeamCtrl](https://github.com/VoidedKN0X/BeamCtrl) | – |
| BinCtrl | Waste collection calendar for Belgium, with reminders | [BinCtrl](https://github.com/VoidedKN0X/BinCtrl) | [BinCtrl-Linux](https://github.com/VoidedKN0X/BinCtrl-Linux) |
| CallCtrl | Phone app: dialer, call history and in-call screen | [CallCtrl](https://github.com/VoidedKN0X/CallCtrl) | – |
| CameraCtrl | Private camera with RAW (DNG) on every lens | [CameraCtrl](https://github.com/VoidedKN0X/CameraCtrl) | [CameraCtrl-Linux](https://github.com/VoidedKN0X/CameraCtrl-Linux) |
| ChatCtrl | Matrix chat client for matrix.org and self-hosted Synapse | [ChatCtrl](https://github.com/VoidedKN0X/ChatCtrl) | [ChatCtrl-Linux](https://github.com/VoidedKN0X/ChatCtrl-Linux) |
| ClockCtrl | Alarms, timers, stopwatch and world clock | [ClockCtrl](https://github.com/VoidedKN0X/ClockCtrl) | [ClockCtrl-Linux](https://github.com/VoidedKN0X/ClockCtrl-Linux) |
| ContactCtrl | Contacts: browse, edit, import and export | [ContactCtrl](https://github.com/VoidedKN0X/ContactCtrl) | – |
| CordCtrl | Unofficial, native Discord client | [CordCtrl](https://github.com/VoidedKN0X/CordCtrl) | [CordCtrl-Linux](https://github.com/VoidedKN0X/CordCtrl-Linux) |
| CraftyCtrl | Manage Minecraft servers on Crafty Controller | [CraftyCtrl](https://github.com/VoidedKN0X/CraftyCtrl) | [CraftyCtrl-Linux](https://github.com/VoidedKN0X/CraftyCtrl-Linux) |
| DateCtrl | Calendar for the calendars on your phone and your accounts | [DateCtrl](https://github.com/VoidedKN0X/DateCtrl) | [DateCtrl-Linux](https://github.com/VoidedKN0X/DateCtrl-Linux) |
| DiagCtrl | Offline phone tests and reports | [DiagCtrl](https://github.com/VoidedKN0X/DiagCtrl) | – |
| DocCtrl | Private, offline viewer for PDFs, e-books and comics | [DocCtrl](https://github.com/VoidedKN0X/DocCtrl) | [DocCtrl-Linux](https://github.com/VoidedKN0X/DocCtrl-Linux) |
| FilesCtrl | File manager with NFS, SMB, SFTP, FTP and WebDAV | [FilesCtrl](https://github.com/VoidedKN0X/FilesCtrl) | [FilesCtrl-Linux](https://github.com/VoidedKN0X/FilesCtrl-Linux) |
| FluxCtrl | Native Fluxer chat client with voice and video calls | [FluxCtrl](https://github.com/VoidedKN0X/FluxCtrl) | [FluxCtrl-Linux](https://github.com/VoidedKN0X/FluxCtrl-Linux) |
| FrigateCtrl | Watch and review your Frigate NVR cameras | [FrigateCtrl](https://github.com/VoidedKN0X/FrigateCtrl) | [FrigateCtrl-Linux](https://github.com/VoidedKN0X/FrigateCtrl-Linux) |
| GalleryCtrl | Private, offline gallery with an encrypted vault | [GalleryCtrl](https://github.com/VoidedKN0X/GalleryCtrl) | [GalleryCtrl-Linux](https://github.com/VoidedKN0X/GalleryCtrl-Linux) |
| HomeCtrl | Native app for your Home Assistant | [HomeCtrl](https://github.com/VoidedKN0X/HomeCtrl) | [HomeCtrl-Linux](https://github.com/VoidedKN0X/HomeCtrl-Linux) |
| ImmichCtrl | Photos and backup for your Immich server | [ImmichCtrl](https://github.com/VoidedKN0X/ImmichCtrl) | [ImmichCtrl-Linux](https://github.com/VoidedKN0X/ImmichCtrl-Linux) |
| JellyCtrl | Movies, shows, music and Live TV from Jellyfin | [JellyCtrl](https://github.com/VoidedKN0X/JellyCtrl) | [JellyCtrl-Linux](https://github.com/VoidedKN0X/JellyCtrl-Linux) |
| LijnCtrl | Live De Lijn bus and tram departures | [LijnCtrl](https://github.com/VoidedKN0X/LijnCtrl) | [LijnCtrl-Linux](https://github.com/VoidedKN0X/LijnCtrl-Linux) |
| LinkCtrl | Connect your phone and computer (KDE Connect) | [LinkCtrl](https://github.com/VoidedKN0X/LinkCtrl) | [LinkCtrl-Linux](https://github.com/VoidedKN0X/LinkCtrl-Linux) |
| LumenCtrl | Private, offline photo and video editor | [LumenCtrl](https://github.com/VoidedKN0X/LumenCtrl) | [LumenCtrl-Linux](https://github.com/VoidedKN0X/LumenCtrl-Linux) |
| MailCtrl | Email for Gmail and Proton Mail | [MailCtrl](https://github.com/VoidedKN0X/MailCtrl) | [MailCtrl-Linux](https://github.com/VoidedKN0X/MailCtrl-Linux) |
| MapsCtrl | Private, offline maps and navigation | [MapsCtrl](https://github.com/VoidedKN0X/MapsCtrl) | [MapsCtrl-Linux](https://github.com/VoidedKN0X/MapsCtrl-Linux) |
| MemoCtrl | Notes on your Memos server | [MemoCtrl](https://github.com/VoidedKN0X/MemoCtrl) | [MemoCtrl-Linux](https://github.com/VoidedKN0X/MemoCtrl-Linux) |
| NaviCtrl | Music player for Navidrome servers | [NaviCtrl](https://github.com/VoidedKN0X/NaviCtrl) | [NaviCtrl-Linux](https://github.com/VoidedKN0X/NaviCtrl-Linux) |
| NtfyCtrl | Shared ntfy push service for the Ctrl apps, with topics and history | – | [NtfyCtrl-Linux](https://github.com/VoidedKN0X/NtfyCtrl-Linux) |
| PaperCtrl | Scan and browse documents on Paperless-ngx | [PaperCtrl](https://github.com/VoidedKN0X/PaperCtrl) | [PaperCtrl-Linux](https://github.com/VoidedKN0X/PaperCtrl-Linux) |
| PrintCtrl | Bambu Lab printers through Bambuddy, and Spoolman spools | [PrintCtrl](https://github.com/VoidedKN0X/PrintCtrl) | [PrintCtrl-Linux](https://github.com/VoidedKN0X/PrintCtrl-Linux) |
| ProxCtrl | Manage your Proxmox VE server | [ProxCtrl](https://github.com/VoidedKN0X/ProxCtrl) | [ProxCtrl-Linux](https://github.com/VoidedKN0X/ProxCtrl-Linux) |
| RecorderCtrl | Private, offline voice recorder | [RecorderCtrl](https://github.com/VoidedKN0X/RecorderCtrl) | [RecorderCtrl-Linux](https://github.com/VoidedKN0X/RecorderCtrl-Linux) |
| ReelCtrl | Video and music player for the files on your phone and network streams | [ReelCtrl](https://github.com/VoidedKN0X/ReelCtrl) | [ReelCtrl-Linux](https://github.com/VoidedKN0X/ReelCtrl-Linux) |
| RideCtrl | Offline maintenance, fuel and mod log for your vehicles | [RideCtrl](https://github.com/VoidedKN0X/RideCtrl) | [RideCtrl-Linux](https://github.com/VoidedKN0X/RideCtrl-Linux) |
| SeerrCtrl | Request movies and shows on Seerr / Jellyseerr | [SeerrCtrl](https://github.com/VoidedKN0X/SeerrCtrl) | [SeerrCtrl-Linux](https://github.com/VoidedKN0X/SeerrCtrl-Linux) |
| SendCtrl | Send files and text to nearby devices with LocalSend | [SendCtrl](https://github.com/VoidedKN0X/SendCtrl) | [SendCtrl-Linux](https://github.com/VoidedKN0X/SendCtrl-Linux) |
| ShutterCtrl | Remote control and photo transfer for Canon cameras | [ShutterCtrl](https://github.com/VoidedKN0X/ShutterCtrl) | – |
| SkyCtrl | Weather, air quality, pollen and warnings for your places | [SkyCtrl](https://github.com/VoidedKN0X/SkyCtrl) | [SkyCtrl-Linux](https://github.com/VoidedKN0X/SkyCtrl-Linux) |
| SoundCtrl | JBL headphones and speakers, without the account | [SoundCtrl](https://github.com/VoidedKN0X/SoundCtrl) | – |
| SumCtrl | Offline calculator, unit converter and work tools | [SumCtrl](https://github.com/VoidedKN0X/SumCtrl) | [SumCtrl-Linux](https://github.com/VoidedKN0X/SumCtrl-Linux) |
| SynapseCtrl | Administer your Matrix Synapse server | [SynapseCtrl](https://github.com/VoidedKN0X/SynapseCtrl) | [SynapseCtrl-Linux](https://github.com/VoidedKN0X/SynapseCtrl-Linux) |
| TalkCtrl | Cardo intercom settings, radio and updates | [TalkCtrl](https://github.com/VoidedKN0X/TalkCtrl) | – |
| TapoCtrl | Tapo plugs, bulbs and cameras on your home network | [TapoCtrl](https://github.com/VoidedKN0X/TapoCtrl) | [TapoCtrl-Linux](https://github.com/VoidedKN0X/TapoCtrl-Linux) |
| **TextCtrl** (this app) | Private SMS and MMS messaging | [TextCtrl](https://github.com/VoidedKN0X/TextCtrl) | – |
| TrueCtrl | Monitor and manage your TrueNAS server | [TrueCtrl](https://github.com/VoidedKN0X/TrueCtrl) | [TrueCtrl-Linux](https://github.com/VoidedKN0X/TrueCtrl-Linux) |
| TubeCtrl | YouTube without ads, with SponsorBlock, Return YouTube Dislike and DeArrow | [TubeCtrl](https://github.com/VoidedKN0X/TubeCtrl) | [TubeCtrl-Linux](https://github.com/VoidedKN0X/TubeCtrl-Linux) |
| VaultCtrl | Bitwarden and Vaultwarden password manager | [VaultCtrl](https://github.com/VoidedKN0X/VaultCtrl) | [VaultCtrl-Linux](https://github.com/VoidedKN0X/VaultCtrl-Linux) |
| WakeCtrl | Keep the screen awake, per app or while charging | [WakeCtrl](https://github.com/VoidedKN0X/WakeCtrl) | – |
| WrtCtrl | Manage your OpenWrt router | [WrtCtrl](https://github.com/VoidedKN0X/WrtCtrl) | [WrtCtrl-Linux](https://github.com/VoidedKN0X/WrtCtrl-Linux) |

## License

TextCtrl is licensed under the [GNU General Public License v3.0](LICENSE). © VKNXWorks

The app uses your phone's own fonts; none are bundled.
