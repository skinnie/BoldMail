# BoldMail Probe 0.0.4 for BlackBerry Bold 9900

Updating from an earlier version? Install the new JAD and all matching CODs from a fresh folder over the existing app. Keep app data. Skip seed setup if IMAP already passed. Click a failed row for its full diagnostic.
 
Version 0.0.4 limits optional client-signature hash tracking to algorithms implemented by the bundled TLS library. Server certificate validation and handshake verification remain enabled. No client certificate is needed for this test if the server accepts an empty client chain.
 
For SMTP errors, exit and reopen BoldMail. Choose Test SMTP 465 only first. Repeat from a fresh launch with Test SMTP 587 only. Record the port, handshake stage, selected cipher type if shown, exception type and alert. Neither test sends credentials.

Experimental unsigned native OS 7.1 diagnostic. Start with **Test connections**. It needs no account. Use a separate test mailbox for the optional read-only check. The TLS implementation checks the hostname and an ordered chain against bundled roots, without revocation lookup. It has not been audited for private mail.

## First install

1. Extract the ZIP on a trusted computer. Copy boldmail.jad and **all** boldmail*.cod files together to a new folder on the card.
2. Open the extracted setup_https.html offline on the computer. Generate a fresh 48-byte file and save it at BlackBerry/boldmail.bin on the card. Alternatively run setup_https.py with the card root as its argument. Keep this file private and delete extra copies. Never reuse the podcasts seed. The first test imports and removes this file. Repeat setup only after clearing app data.
3. Eject the card, disconnect USB and open boldmail.jad on the phone. Allow network and card access. Check the phone date and time.
4. Choose Test connections. Scroll up to check for IMAP passed, SMTP 465 passed and SMTP 587 passed. Click a line for details. T and B jump to the top and bottom. Back cancels or clears results. Menu offers the same actions.
5. To test carrier TCP, enable mobile data, configure the carrier Internet APN and turn Wi-Fi off. Select Network to cycle through Wi-Fi only, Mobile data and Auto. Auto tries Wi-Fi first and falls back on socket-open failure only. The phone chooses EDGE or 3G according to carrier coverage. Data charges can apply. The app starts in Wi-Fi only each launch.
6. Optional — choose Check inbox. Enter the complete email address and a dedicated Google app password, never your normal password. Spaces between groups are fine. Revoke the app password after testing. No credentials or message headers are saved by the app. Results remain onscreen until Back or exit. Avoid sharing screenshots containing mail.

The probe connects directly to imap.gmail.com on 993 and smtp.gmail.com on 465 (implicit TLS) and 587 (mandatory STARTTLS followed by a fresh EHLO). DNS and TCP are reported together. SMTP checks greeting and EHLO only. Check inbox uses IMAP EXAMINE and BODY.PEEK for up to five recent From and Subject headers, capped at 4096 bytes each. Encoded MIME words may appear as raw text. No message bodies, sending, background sync or notification support. A blocked OS socket open may take time to cancel.
