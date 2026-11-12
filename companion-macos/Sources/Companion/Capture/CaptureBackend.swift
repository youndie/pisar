/// What captures audio for a session: the Core Audio tap and the microphone in production, a fake in
/// tests. `start` delivers frames on its own threads until `stop` returns; `stop` returns only after
/// the last frame was delivered, so `stopped` is the stream's last word about it.
public protocol CaptureBackend: AnyObject {
    func start(source: CaptureSource, microphone: String, onAudio: @escaping (AudioFrame) -> Void) throws
    func stop()
}
