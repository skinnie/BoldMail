# Direct TLS on BlackBerry OS 7.1

This guide records the Bold 9900 work from BoldPodcasts-Native and BoldMail. It applies to unsigned native Java apps using the SocketTLS Java ME port of Bouncy Castle. The code runs in the app. It leaves the OS TLS connector, browser, stock Messages app and other installed apps unchanged.

## What worked on the phone

The owner reported direct Wi-Fi podcast playback, Gmail IMAP authentication and a mailbox count of 2,182. Both SMTP connection checks passed after the 0.0.4 change. The SMTP probe stopped after greeting and EHLO. It did not authenticate or deliver mail. The owner later confirmed sending and receiving Gmail with BoldMail 0.1.0. Carrier routing and the new 0.2.0 UI need separate hardware checks. Desktop tests use generated certificates, simulated accounts and local streams.

## Porting to another app

1. See [build.sh](build.sh) for the JDK 8, CLDC, ProGuard and RAPC pipeline. The vendored source subset is sufficient for BoldMail. Use the complete matching SocketTLS source tree if another app requires more classes. Avoid mixing Bouncy Castle versions. Keep both licence notices.
2. Build the client, trust verifier and session random source from [BoldHTTPS](vendor/BoldHTTPS/src/boldhttps). Package the roots produced by [roots.py](vendor/BoldHTTPS/roots.py) at the classpath root. Rebuild for trust store updates. The app clock must be correct.
3. Give each app a unique RMS record store and card filename. Replace both names consistently in SessionRandom and the offline setup helpers. Generate a fresh private 48-byte seed once per install. For BoldMail the path is `file:///SDCard/BlackBerry/boldmail.bin` and the store is `BoldMailSeed1`. The app imports and removes the file. It advances the persistent state before using the generator. Keep app data on update. Never ship a seed, reuse another app's seed or restore a stale copy of the RNG state.
4. Choose a user-visible route. Open the socket on a worker thread. For direct Wi-Fi try `;deviceside=true;interface=wifi` then `;interface=wifi`. Carrier TCP uses `;deviceside=true` with the phone's configured APN. The radio selects EDGE or 3G. Auto mode in BoldMail retries the socket open over carrier data only after user opt-in. Avoid automatic retransmission of mail after a connection loss.
5. For HTTP GET use the workspace BoldHTTPS NetConnection. For other protocols see [Probe.java](src/boldhttps/Probe.java). Use the DNS hostname for SNI and certificate identity checks. Set up session randomness first, then connect a TlsClientProtocol to the socket streams. After a successful handshake, use only its encrypted streams. Close both streams and the socket on success, error or cancellation.
6. Keep bounded reads and diagnostics. Record stage, port, cipher, alert origin and exception class. Never record passwords, tokens, message contents, raw AUTH commands or the random seed. Return UI changes to the event thread.

This client offers TLS 1.2 with ECDHE and AES-128-GCM, using RSA or ECDSA server authentication. It verifies hostname and a limited ordered certificate chain against bundled roots. It lacks revocation checks, TLS 1.3 and a general-purpose certificate path builder. The legacy library has not been independently audited. Test each target service.

## The SMTP error 80 fix

The handset showed **Handshake 13**, **ECDHE-ECDSA**, **Read IllegalArgumentException**, then **local internal_error(80)** on both ports. The same client had already completed IMAP. Handshake 13 is [CertificateRequest in TLS 1.2](https://www.rfc-editor.org/rfc/rfc5246#section-7.4.4). A server can request a client certificate and still accept an empty chain.

In this old port, TlsClientProtocol parses the request and calls TlsUtils.trackHashAlgorithms. It interprets the first byte of modern signature scheme IDs as a standalone hash ID. For example, 0x0804 starts with 8. This version's createHash accepts only IDs 1 through 6. The unsupported ID throws IllegalArgumentException and safeReadRecord turns it into local alert 80.

The build copies TlsUtils.java into out and changes **only** the condition in trackHashAlgorithms. It checks that the original condition occurs exactly once and compiles the generated file explicitly. Review any new upstream version before carrying this forward.

```java
if (hashAlgorithm >= HashAlgorithm.md5 && hashAlgorithm <= HashAlgorithm.sha512)
{
    handshakeHash.trackHashAlgorithm(hashAlgorithm);
}
```

This bounds optional client-signature hash bookkeeping to implemented IDs. It does not enable any new cipher, change the negotiated handshake hash, bypass server authentication or disable Finished verification. BoldMail has no client certificate and uses the library's standard empty-chain response. Services that require mutual TLS need separate support.

**Other apps must opt in.** Copy the guarded TlsUtils build step and the extra javac source argument from build.sh when using this exact snapshot. The upstream tree and existing podcast releases remain unchanged. A generic error 80 alone is insufficient evidence for applying this fix.

## Diagnosing connections

| Last successful step | Check next |
|---|---|
| No seed import | Card path, 48-byte length, permissions, RMS availability |
| DNS / TCP failed | Confirm actual Wi-Fi association or mobile data and APN. This combined stage cannot distinguish DNS from port failure. |
| TCP connected | Confirm implicit TLS versus STARTTLS, hostname, clock and certificate chain |
| CertificateRequest and local error 80 | Compare exception class with the reproduction above |
| TLS and greeting passed | Check protocol capabilities and account sign-in policy |
| SMTP DATA sent, final result missing | Check Sent before retrying. A second delivery is possible. |

[Gmail's protocol guide](https://developers.google.com/workspace/gmail/imap/imap-smtp) specifies implicit TLS for IMAP 993 and SMTP 465. On SMTP 587 require STARTTLS in EHLO, obtain a 220 response, establish verified TLS and issue EHLO again before authentication. An eligible account can use a dedicated [app password](https://support.google.com/accounts/answer/185833). Never request a normal Google password.

## Regression tests

Run `./build.sh` then `./test.sh` in BoldMail. [The TLS fixture](tests/smtp_tls.py) connects the compiled Java client to a local OpenSSL server through pipes. It tests ECDSA with and without a certificate request, implicit and upgraded TLS, simulated SMTP submission and hostname rejection. Before the fix, the optional request reproduced the handset exception on both ports. The fixture uses temporary test roots and a mocked RMS store. Never include these in a release.

Verify each JAD sibling, checksum, root and launcher image inside the shipped CODs. Desktop tests cannot validate native UI behaviour, carrier routing, Java API signing requirements or actual Gmail acceptance. Test Wi-Fi and mobile separately on the phone.
