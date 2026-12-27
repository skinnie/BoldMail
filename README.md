# BoldMail 0.2.1

Native standalone Gmail client for the BlackBerry Bold 9900 running OS 7.1. Experimental handset build. No BIS, proxy or companion server. The first install uses an offline computer once to generate the app's private random seed.

## Install or update

**Already using BoldMail or the working probe?** Keep the app and its data. Extract the new ZIP to a fresh folder and install its JAD with all matching CODs. Skip seed generation. Never mix sibling CODs from different builds.

For a new install, extract the ZIP on a trusted computer. Open setup_https.html locally and save a new private 48-byte file at `BlackBerry/boldmail.bin` on the microSD card. Alternatively run setup_https.py with the card root as its argument. Never reuse a podcast seed or upload the file. The app imports it on first connection and removes it. Copy the JAD and all CODs to a separate folder on the card. Disconnect USB, open boldmail.jad and allow Internet and card access. Check the phone date and time.

## On the Bold

1. Connect to Wi-Fi and choose Open inbox. Use your complete Gmail address and a dedicated [Google app password](https://support.google.com/accounts/answer/185833). The app only keeps the password in memory. Back from the inbox backgrounds the session. Use Menu → Sign out to end it.
2. Tap a message or click the trackpad to read. A closed gold envelope indicates unread mail. Dates and times use the sender’s header. The inbox shows 25 messages per page, newest first. Use Menu → Refresh for new mail. A small flag marks Gmail stars. Menu → Find on this page filters the current page by sender or subject, with options for unread and starred mail. Back restores the previous selection.
3. Tap Compose, Reply or Forward in the inbox or reader. On the inbox trackpad, move horizontally to focus an action and click to select. Forward includes editable text from the available preview. It excludes attachments.
4. Contacts opens read-only. Choose the default address book or one of the lists the phone exposes. Leave the search empty for the first 50 email addresses. If access is denied, type a recipient manually. The app does not upload the address book. The native email fields support BlackBerry address entry conventions. Select Emoji to insert a Unicode symbol in the message body.
5. Check the recipient, especially when Reply-To differs from From. Choose Send and confirm. If delivery becomes uncertain, check Sent in Gmail before retrying.

## Settings

- **Accounts** lets you add Gmail addresses, select a default and remove addresses from this device. A successful sign-in remembers the address if you leave the box checked. Switch accounts by signing out. Removing the saved address does not remove any Gmail messages or exported files.
- **Theme and Inbox** choose Dark or Light, and one or two lines per message. The inbox and message text follow the theme. Native system forms and dialogs use the handset theme. Keyboard reference is under Settings → Keyboard shortcuts.
- **Emoji** defaults to the system font. Check the system font sample in Settings. If glyphs are missing, select Readable names for the picker and received previews. Named entries inserted with the picker are converted to Unicode on send. Other unsupported supplementary emoji show a code point in this mode.
- **Save text to** sets the destination for Menu → Save message as text in the reader. A confirmed export writes a plain UTF-8 text file under `store/home/user/BoldMail/` or `SDCard/BlackBerry/BoldMail/`. This file remains readable outside the app after sign-out. No automatic mail cache. The one-time seed path stays on the SD card.
- **Network and Outgoing** select Wi-Fi only (initial default), direct carrier TCP or Auto, and SMTP 465 or 587 with mandatory STARTTLS. Auto can incur carrier charges after a Wi-Fi socket-open failure. Set the carrier Internet APN. The handset chooses EDGE or 3G. Saved network choices persist after restart.
- Choose **Save settings** to apply choices. Back discards pending changes. Test connections is available from Settings when signed out.

The reader requests the first 48 KiB of message source and displays plain text or a basic text extraction from HTML. No remote images load. Long messages and complex MIME layouts may give incomplete previews. Reading leaves Gmail flags unchanged. Single-recipient plain-text sending only. No saved drafts, push or background sync. This legacy TLS implementation checks server identity and bundled roots without revocation lookup. It has not been audited for sensitive mail.

See [firmware compatibility notes](FIRMWARE.md) for what the extracted OS modules tell us and what needs on-device verification.

## Build and verification

Run `./build.sh` then `./test.sh` on Linux. Override JDK with a JDK 8 bin directory, SDK with the BlackBerry SDK root containing lib/net_rim_api.jar and bin/rapc.jar, and PG with the ProGuard 6.2.2 base JAR if using a different toolchain layout. Also install Python 3 with Pillow, OpenSSL, Mozilla CA certificates, gdk-pixbuf-thumbnailer and zip. Proprietary SDK files are external. The generated BoldMail-0.2.1-9900.zip includes installation files and licences.

See [Direct TLS on OS 7.1](TLS-OS71.md) for reuse in other apps, the SMTP error 80 fix and test coverage. The owner confirmed sending and receiving mail on 0.1.0 with a Bold 9900. Version 0.2.1 still needs a device test, especially for contact permissions, emoji glyphs and storage paths.

## Credits and licences

- [wumbomumbo/SocketTLS](https://github.com/wumbomumbo/SocketTLS/tree/52b31c2359edcec2c1b594bb9981fc393fb7dd2b) provided the BlackBerry OS port and Java compatibility classes. Copyright © 2025 wumbomumbo. See the [MIT notice](vendor/SocketTLS/LICENSE).
- [The Legion of the Bouncy Castle](https://github.com/bcgit/bc-java) developed the underlying TLS and cryptography library. This app uses the legacy Java ME sources distributed with SocketTLS. See the [2000–2016 licence notice](vendor/SocketTLS/src/org/bouncycastle/LICENSE.java).

BoldHTTPS provides the application-specific certificate checks, trust store packaging and one-time seed setup. BoldMail adds the mail protocols, native interface and [CertificateRequest compatibility change](TLS-OS71.md). Both upstream notices ship in the installer ZIP. Keep them with redistributed copies. The upstream licences apply to their respective components.
