import Companion

// Nothing to capture yet: it prints the protocol version it would announce, so the build has a
// binary to run and the app's side of the handshake has something to read.
print("pisar-companion protocol \(ProtocolVersion.current)")
