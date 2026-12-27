# BoldMail 0.1.0

Native standalone Gmail client for the BlackBerry Bold 9900 running OS 7.1. Experimental handset build. No BIS, proxy or companion server. The first install uses an offline computer once to generate the app's private random seed.

## Install or update

**Already using the working probe?** Keep the app and its data. Extract the new ZIP to a fresh folder and install its JAD with all matching CODs. Skip seed generation. Never mix sibling CODs from different builds.

For a new install, extract the ZIP on a trusted computer. Open setup_https.html locally and save a new private 48-byte file at `BlackBerry/boldmail.bin` on the microSD card. Alternatively run setup_https.py with the card root as its argument. Never reuse a podcast seed or upload the file. The app imports it on first connection and removes it. Copy the JAD and all CODs to a separate folder on the card. Disconnect USB, open boldmail.jad and allow Internet and card access. Check the phone date and time.

## On the Bold

1. Connect to Wi-Fi. Test connections checks Gmail without signing in. The Menu also provides individual SMTP tests. Click any result for details.
2. Open inbox with your complete Gmail address and a dedicated [Google app password](https://support.google.com/accounts/answer/185833). Use a test account. The app holds credentials in memory for the session. Back from the inbox signs out. Switching apps leaves the session open.
3. Scroll through 25 messages per page, newest first. An asterisk indicates unread mail. Select Older or Newer at the bottom. Click the trackpad, tap or press Enter to read. T and B jump to the top and bottom. F refreshes the latest page.
4. Press C to compose or R to reply. Check the recipient, especially when Reply-To differs from From. Choose Send and confirm. SMTP 465 is the default. Select Outgoing mail on the home screen to switch to 587 with mandatory STARTTLS. A connection loss during submission may leave delivery uncertain. Check Sent before retrying.
5. For carrier data, configure the Internet APN and enable mobile data. Network cycles through Wi-Fi only, Mobile data and Auto. Auto tries Wi-Fi first and can incur carrier charges after a socket-open failure. The carrier and handset select EDGE or 3G. The app defaults to Wi-Fi each launch.

The reader requests the first 48 KiB of message source and displays plain text or a basic text extraction from HTML. No remote images load. Long messages, attachments, uncommon character sets and complex MIME layouts may give incomplete previews. Reading leaves Gmail flags unchanged. Single-recipient plain-text sending only. No saved drafts, offline storage, push or background sync. This legacy TLS implementation checks server identity and bundled roots without revocation lookup. It has not been audited for sensitive mail.

## Build and verification

Run `./build.sh` then `./test.sh` on Linux. Override JDK with a JDK 8 bin directory, SDK with the BlackBerry SDK root containing lib/net_rim_api.jar and bin/rapc.jar, and PG with the ProGuard 6.2.2 base JAR if using a different toolchain layout. Also install Python 3 with Pillow, OpenSSL, Mozilla CA certificates, gdk-pixbuf-thumbnailer and zip. Proprietary SDK files are external. The generated BoldMail-0.1.0-9900.zip includes installation files and licences.

See [Direct TLS on OS 7.1](TLS-OS71.md) for reuse in other apps, the SMTP error 80 fix and test coverage. The 0.0.4 probe passed connection checks on the owner's phone. Confirm 0.1.0 on hardware by opening one message and sending a short test to yourself before using it further.

## Credits and licences

- [wumbomumbo/SocketTLS](https://github.com/wumbomumbo/SocketTLS/tree/52b31c2359edcec2c1b594bb9981fc393fb7dd2b) provided the BlackBerry OS port and Java compatibility classes. Copyright © 2025 wumbomumbo. See the [MIT notice](vendor/SocketTLS/LICENSE).
- [The Legion of the Bouncy Castle](https://github.com/bcgit/bc-java) developed the underlying TLS and cryptography library. This app uses the legacy Java ME sources distributed with SocketTLS. See the [2000–2016 licence notice](vendor/SocketTLS/src/org/bouncycastle/LICENSE.java).

BoldHTTPS provides the application-specific certificate checks, trust store packaging and one-time seed setup. BoldMail adds the mail protocols, native interface and [CertificateRequest compatibility change](TLS-OS71.md). Both upstream notices ship in the installer ZIP. Keep them with redistributed copies. The upstream licences apply to their respective components.
