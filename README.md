# BoldMail 0.3.3

Native standalone Gmail client for the BlackBerry Bold 9900 running OS 7.1. Experimental handset build. No BIS, proxy or companion server. The first install uses an offline computer once to generate the app's private random seed.

## Install or update

**Already using BoldMail or the working probe?** Keep the app and its data. Extract the new ZIP to a fresh folder and install its JAD with all matching CODs. Skip seed generation. Never mix sibling CODs from different builds.

For a new install, extract the ZIP on a trusted computer. Open setup_https.html locally and save a new private 48-byte file at `BlackBerry/boldmail.bin` on the microSD card. Alternatively run setup_https.py with the card root as its argument. Never reuse a podcast seed or upload the file. The app imports it on first connection and removes it. Copy the JAD and all CODs to a separate folder on the card. Disconnect USB, open boldmail.jad and allow Internet and card access. Check the phone date and time.

## On the Bold

1. Connect to Wi-Fi and choose Open inbox. Use your complete Gmail address and a dedicated [Google app password](https://support.google.com/accounts/answer/185833). The app only keeps the password in memory. Back from the inbox backgrounds the session. Use Menu → Sign out to end it.
2. Tap a message or click the trackpad to read. A closed gold envelope indicates unread mail. Dates and times use the sender’s header. The inbox shows 25 messages per page, newest first. Use Menu → Refresh for new mail. A small flag marks Gmail stars. Menu → Find on this page filters the current page by sender or subject, with options for unread and starred mail. Back restores the previous selection.
3. Tap Compose, Reply or Forward in the inbox or reader. On the inbox trackpad, move horizontally to focus an action and click to select. Forward includes editable text from the available preview. It excludes attachments.
4. Contacts opens read-only. Choose the default address book or one of the lists the phone exposes. Leave the search empty for the first 50 email addresses. If access is denied, type a recipient manually. The app does not upload the address book. Select Emoji to insert a Unicode symbol in the message body.
5. Check the recipient, especially when Reply-To differs from From. Choose Send and confirm. If delivery becomes uncertain, check Sent in Gmail before retrying.

## Reading mail on slow connections

- BoldMail keeps up to four pages and roughly 240K characters of message data in memory per session. A line under the envelope marks a cached preview. Back and reopen works without another download while the preview is cached. Refresh preserves the selected message when possible. The app reuses an IMAP connection briefly and retries interrupted reads on a fresh connection.
- Settings → Initial text starts at 8 KiB. Load more requests additional text up to 192 KiB of encoded source. The reader prefers plain text, simplifies HTML and loads no remote images. Complex MIME messages may display incompletely. Tap an attachment to save it separately (384 KiB encoded maximum).
- **Keep inbox on phone after sign-out** is off by default. This saves the newest 25 headers and cached previews on that page in the phone's app storage. Open inbox → enter the address → Open saved inbox offline works without a password. Use Settings → Erase saved inbox to delete that copy. Disabling new saves alone leaves the previous copy. Sign out clears session memory.
- Use Menu → Folders to switch Gmail labels, or Move to folder when the server supports MOVE. To archive, move to All Mail if available. Star and Mark read or unread update Gmail. Reading preserves flags unless Mark read on open is enabled.
- Settings → Refresh (minutes) accepts any whole number from 1 to 9999. Leave it blank or enter 0 for manual refresh (the default). Automatic checks work while signed in with the first Inbox page open, including after Back backgrounds the app. Vibration is optional. Checks use the configured network. Manual Refresh reloads flags changed elsewhere.

## Writing and organizing

- Separate addresses with commas. To, Cc and Bcc support up to 30 unique recipients in total. Check Reply all before sending, especially for aliases and long recipient lists. Use Menu for an editable reply with the original text, a template or one file up to 256 KiB. The reader can also create a phone appointment or task, or save an editable memo as an unencrypted text file in the selected export folder.
- Save draft and Queue for later keep local copies. Open them from Menu → Drafts and Outbox, then choose Send when connected. Pending and failed mail require manual submission. Undo send cancels during the configured delay only. If the app shows Check Sent, verify Gmail delivery before resending.
- **Privacy** — the phone stores drafts, queued mail, outgoing attachments, temporary submission copies and optional inbox snapshots without additional encryption. Anyone with access to the app can read saved mail. Removing an account deletes those local records. Exported files and phone organizer entries remain. The signature and quick reply template are shared across accounts.

## Settings

- **Accounts** lets you add Gmail addresses, select a default and remove addresses from this device. A successful sign-in remembers the address if you leave the box checked. Switch accounts by signing out. Removing the saved address does not remove any Gmail messages or exported files.
- **Theme and Inbox** choose Dark or Light, and one or two lines per message. The inbox and the full message reader, including its controls, follow the theme. Native system forms and dialogs use the handset theme. Keyboard reference is under Settings → Keyboard shortcuts.
- **Emoji** defaults to Automatic. BoldMail checks how the phone draws each picker symbol and uses names for blank or missing glyphs. Select Readable names to force text labels. The Settings preview follows your selection. Named entries inserted with the picker are converted to Unicode on send. Other unsupported supplementary emoji show a code point in this mode.
- **Save files to** sets the destination for Menu → Save message as text in the reader. A confirmed export writes a plain UTF-8 text file under `store/home/user/BoldMail/` or `SDCard/BlackBerry/BoldMail/`. This file remains readable outside the app after sign-out. The one-time seed path stays on the SD card.
- **Network and Outgoing** select Wi-Fi only (initial default), direct carrier TCP or Auto, and SMTP 465 or 587 with mandatory STARTTLS. Auto can incur carrier charges after a Wi-Fi socket-open failure. Set the carrier Internet APN. The handset chooses EDGE or 3G. Saved network choices persist after restart.
- Choose **Save settings** to apply choices. Back discards pending changes. Test connections is available from Settings when signed out.

This legacy TLS implementation checks server identity and bundled roots without revocation lookup. It has not been audited for sensitive mail.

## Build and verification

Run `./build.sh` then `./test.sh` on Linux. Override JDK with a JDK 8 bin directory, SDK with the BlackBerry SDK root containing lib/net_rim_api.jar and bin/rapc.jar, and PG with the ProGuard 6.2.2 base JAR if using a different toolchain layout. Also install Python 3 with Pillow, OpenSSL, Mozilla CA certificates, gdk-pixbuf-thumbnailer and zip. Proprietary SDK files are external. The generated BoldMail-0.3.3-9900.zip includes installation files and licences.

See [Direct TLS on OS 7.1](TLS-OS71.md) for reuse in other apps, the SMTP error 80 fix and test coverage. The owner confirmed sending and receiving mail on 0.1.0 with a Bold 9900. Version 0.3.3 still needs a device test, especially for contact permissions, emoji glyphs and storage paths.

## Credits and licences

- [wumbomumbo/SocketTLS](https://github.com/wumbomumbo/SocketTLS/tree/52b31c2359edcec2c1b594bb9981fc393fb7dd2b) provided the BlackBerry OS port and Java compatibility classes. Copyright © 2025 wumbomumbo. See the [MIT notice](vendor/SocketTLS/LICENSE).
- [The Legion of the Bouncy Castle](https://github.com/bcgit/bc-java) developed the underlying TLS and cryptography library. This app uses the legacy Java ME sources distributed with SocketTLS. See the [2000–2016 licence notice](vendor/SocketTLS/src/org/bouncycastle/LICENSE.java).

BoldHTTPS provides the application-specific certificate checks, trust store packaging and one-time seed setup. BoldMail adds the mail protocols, native interface and [CertificateRequest compatibility change](TLS-OS71.md). Both upstream notices ship in the installer ZIP. Keep them with redistributed copies. The upstream licences apply to their respective components.
