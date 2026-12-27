# Build dependencies

BoldHTTPS contains the shared workspace TLS client, trust verifier, seed provisioning and root bundler used for this release. The maintained sources in the bbapps workspace live in the sibling BoldHTTPS directory.

SocketTLS contains the transitive Java sources required by this app from the local 2026-12-24 [SocketTLS](https://github.com/wumbomumbo/SocketTLS) snapshot, including its Java ME Bouncy Castle port. See [SocketTLS licence](SocketTLS/LICENSE) and [Bouncy Castle licence](SocketTLS/src/org/bouncycastle/LICENSE.java). These are legacy sources. The build applies the documented compatibility change in the generated output directory. Review before using for sensitive messages.

Set LIB or SOCKET to build against an updated local source tree. Run the TLS integration tests after changes.
