// The companion process (docs/api/endpoint-companion-protocol.md): frames from the app on stdin, frames to
// the app on stdout, its log on stderr. It exits when stdin closes — the app is gone.

#include <windows.h>

#include <objbase.h>

#include <chrono>
#include <condition_variable>
#include <cstdio>
#include <deque>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

#include "capture/Wasapi.h"
#include "protocol/Protocol.h"
#include "session/Session.h"

namespace {

void log(const std::string& text) {
    std::string line = text + "\n";
    DWORD written = 0;
    WriteFile(GetStdHandle(STD_ERROR_HANDLE), line.data(), static_cast<DWORD>(line.size()), &written, nullptr);
}

/// Frames onto stdout from a thread of its own, in the order they were emitted, as companion-macos does
/// with its serial queue. WASAPI's threads only append: a pipe the app reads slowly never holds a capture
/// thread, which would cost audio (B-66).
class Writer {
public:
    explicit Writer(HANDLE out) : out_(out), thread_([this] { run(); }) {}

    void push(std::vector<std::uint8_t> bytes) {
        {
            std::lock_guard lock(mutex_);
            if (broken_) return;
            queue_.push_back(std::move(bytes));
        }
        ready_.notify_one();
    }

    /// Everything emitted so far is written, then the thread ends.
    void finish() {
        {
            std::lock_guard lock(mutex_);
            done_ = true;
        }
        ready_.notify_one();
        thread_.join();
    }

private:
    void run() {
        while (true) {
            std::vector<std::uint8_t> bytes;
            {
                std::unique_lock lock(mutex_);
                ready_.wait(lock, [this] { return done_ || !queue_.empty(); });
                if (queue_.empty()) return;
                bytes = std::move(queue_.front());
                queue_.pop_front();
            }
            const std::uint8_t* p = bytes.data();
            std::size_t left = bytes.size();
            while (left > 0) {
                DWORD written = 0;
                if (!WriteFile(out_, p, static_cast<DWORD>(left), &written, nullptr) || written == 0) {
                    std::lock_guard lock(mutex_);
                    broken_ = true;  // the app stopped reading; stdin's end tells us to go
                    queue_.clear();
                    return;
                }
                p += written;
                left -= written;
            }
        }
    }

    HANDLE out_;
    std::mutex mutex_;
    std::condition_variable ready_;
    std::deque<std::vector<std::uint8_t>> queue_;
    bool done_ = false;
    bool broken_ = false;
    std::thread thread_;
};

}  // namespace

int main() {
    // The main thread speaks COM too: the backend's clients are created on it.
    HRESULT com = CoInitializeEx(nullptr, COINIT_MULTITHREADED);
    HANDLE in = GetStdHandle(STD_INPUT_HANDLE);
    Writer writer(GetStdHandle(STD_OUTPUT_HANDLE));

    pisar::WasapiCapture capture;
    pisar::Session session(
        pisar::liveSources, pisar::liveInputs, capture, [&](const pisar::WireFrame& frame) { writer.push(pisar::encode(frame)); }, 10,
        pisar::liveMicHolders);

    // Once a second, who holds a microphone (B-76); the session asks only while a recording runs. Its own
    // thread, in the COM apartment WASAPI's session enumeration needs.
    std::mutex watchLock;
    std::condition_variable watchWake;
    bool watchDone = false;
    std::thread watch([&] {
        HRESULT c = CoInitializeEx(nullptr, COINIT_MULTITHREADED);
        std::unique_lock lock(watchLock);
        while (!watchWake.wait_for(lock, std::chrono::seconds(1), [&] { return watchDone; })) {
            lock.unlock();
            auto now = std::chrono::duration_cast<std::chrono::nanoseconds>(std::chrono::steady_clock::now().time_since_epoch());
            session.watchMicrophones(static_cast<std::uint64_t>(now.count()));
            lock.lock();
        }
        if (SUCCEEDED(c)) CoUninitialize();
    });

    log("pisar-companion protocol " + pisar::kProtocol.text());
    pisar::WireReader reader;
    std::uint8_t buffer[64 * 1024];
    while (true) {
        DWORD read = 0;
        if (!ReadFile(in, buffer, sizeof buffer, &read, nullptr) || read == 0) break;
        try {
            for (const auto& frame : reader.feed(buffer, read)) session.handle(frame);
        } catch (const std::exception& e) {
            log(std::string("broken stream from the app: ") + e.what());
            break;
        }
    }
    {
        std::lock_guard lock(watchLock);
        watchDone = true;
    }
    watchWake.notify_all();
    watch.join();
    session.shutdown();
    writer.finish();
    if (SUCCEEDED(com)) CoUninitialize();
    return 0;
}
