#include "Wasapi.h"

#include <windows.h>

#include <audioclient.h>
#include <audioclientactivationparams.h>
#include <audiopolicy.h>
#include <avrt.h>
#include <propkeydef.h>
#include <functiondiscoverykeys_devpkey.h>
#include <mmdeviceapi.h>
#include <tlhelp32.h>
#include <wrl/client.h>
#include <wrl/implements.h>

#include <cstdio>
#include <map>

using Microsoft::WRL::ComPtr;

namespace pisar {

namespace {

constexpr std::uint32_t kRate = 48000;
constexpr REFERENCE_TIME kBuffer = 2'000'000;  // 200 ms, in 100 ns units

/// A line of the companion's log, on stderr: what was opened, never the audio.
void trace(const std::string& text) {
    std::string line = "capture: " + text + "\n";
    DWORD written = 0;
    WriteFile(GetStdHandle(STD_ERROR_HANDLE), line.data(), static_cast<DWORD>(line.size()), &written, nullptr);
}

std::string utf8(const wchar_t* w) {
    if (!w) return {};
    int n = WideCharToMultiByte(CP_UTF8, 0, w, -1, nullptr, 0, nullptr, nullptr);
    std::string out(n > 0 ? n - 1 : 0, '\0');
    if (n > 1) WideCharToMultiByte(CP_UTF8, 0, w, -1, out.data(), n, nullptr, nullptr);
    return out;
}

std::wstring wide(const std::string& s) {
    int n = MultiByteToWideChar(CP_UTF8, 0, s.c_str(), -1, nullptr, 0);
    std::wstring out(n > 0 ? n - 1 : 0, L'\0');
    if (n > 1) MultiByteToWideChar(CP_UTF8, 0, s.c_str(), -1, out.data(), n);
    return out;
}

std::string hex(HRESULT hr) {
    char buf[16];
    std::snprintf(buf, sizeof buf, "0x%08lx", static_cast<unsigned long>(hr));
    return buf;
}

void check(HRESULT hr, const std::string& what, const char* permission = nullptr) {
    if (SUCCEEDED(hr)) return;
    if (hr == E_ACCESSDENIED && permission) {
        throw CaptureError(what + ": access denied (" + hex(hr) + "); Windows Settings > Privacy > " + permission, std::string(permission));
    }
    throw CaptureError(what + " failed: " + hex(hr));
}

/// COM on this thread, multithreaded, for as long as the scope lives.
struct Com {
    HRESULT hr;
    Com() : hr(CoInitializeEx(nullptr, COINIT_MULTITHREADED)) {}
    ~Com() {
        if (SUCCEEDED(hr)) CoUninitialize();
    }
};

ComPtr<IMMDeviceEnumerator> enumerator() {
    ComPtr<IMMDeviceEnumerator> e;
    check(CoCreateInstance(__uuidof(MMDeviceEnumerator), nullptr, CLSCTX_ALL, IID_PPV_ARGS(&e)), "MMDeviceEnumerator");
    return e;
}

std::string deviceId(IMMDevice* device) {
    LPWSTR id = nullptr;
    if (FAILED(device->GetId(&id))) return {};
    std::string out = utf8(id);
    CoTaskMemFree(id);
    return out;
}

std::string friendlyName(IMMDevice* device) {
    ComPtr<IPropertyStore> store;
    if (FAILED(device->OpenPropertyStore(STGM_READ, &store))) return {};
    PROPVARIANT v;
    PropVariantInit(&v);
    std::string out;
    if (SUCCEEDED(store->GetValue(PKEY_Device_FriendlyName, &v)) && v.vt == VT_LPWSTR) out = utf8(v.pwszVal);
    PropVariantClear(&v);
    return out;
}

WAVEFORMATEX floatFormat(WORD channels) {
    WAVEFORMATEX f{};
    f.wFormatTag = WAVE_FORMAT_IEEE_FLOAT;
    f.nChannels = channels;
    f.nSamplesPerSec = kRate;
    f.wBitsPerSample = 32;
    f.nBlockAlign = static_cast<WORD>(channels * 4);
    f.nAvgBytesPerSec = kRate * f.nBlockAlign;
    return f;
}

WAVEFORMATEX pcm16Format(WORD channels) {
    WAVEFORMATEX f{};
    f.wFormatTag = WAVE_FORMAT_PCM;
    f.nChannels = channels;
    f.nSamplesPerSec = kRate;
    f.wBitsPerSample = 16;
    f.nBlockAlign = static_cast<WORD>(channels * 2);
    f.nAvgBytesPerSec = kRate * f.nBlockAlign;
    return f;
}

/// The completion of ActivateAudioInterfaceAsync. It has to be agile: the system calls it on a thread
/// of its own.
class Activation : public Microsoft::WRL::RuntimeClass<Microsoft::WRL::RuntimeClassFlags<Microsoft::WRL::ClassicCom>,
                                                      Microsoft::WRL::FtmBase, IActivateAudioInterfaceCompletionHandler> {
public:
    HANDLE done = CreateEventW(nullptr, TRUE, FALSE, nullptr);
    ~Activation() override { CloseHandle(done); }
    STDMETHOD(ActivateCompleted)(IActivateAudioInterfaceAsyncOperation*) override {
        SetEvent(done);
        return S_OK;
    }
};

std::map<std::uint32_t, std::pair<std::uint32_t, std::string>> snapshot() {
    std::map<std::uint32_t, std::pair<std::uint32_t, std::string>> out;
    HANDLE snap = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snap == INVALID_HANDLE_VALUE) return out;
    PROCESSENTRY32W e{};
    e.dwSize = sizeof e;
    for (BOOL ok = Process32FirstW(snap, &e); ok; ok = Process32NextW(snap, &e)) {
        out[e.th32ProcessID] = {e.th32ParentProcessID, utf8(e.szExeFile)};
    }
    CloseHandle(snap);
    return out;
}

}  // namespace

std::uint32_t parentPid() {
    auto all = snapshot();
    auto it = all.find(GetCurrentProcessId());
    return it == all.end() ? 0 : it->second.first;
}

std::vector<ControlMessage::Input> liveInputs() {
    Com com;
    std::vector<ControlMessage::Input> out;
    try {
        auto e = enumerator();
        std::string defaultId;
        ComPtr<IMMDevice> def;
        if (SUCCEEDED(e->GetDefaultAudioEndpoint(eCapture, eConsole, &def))) defaultId = deviceId(def.Get());
        ComPtr<IMMDeviceCollection> devices;
        if (FAILED(e->EnumAudioEndpoints(eCapture, DEVICE_STATE_ACTIVE, &devices))) return out;
        UINT count = 0;
        devices->GetCount(&count);
        for (UINT i = 0; i < count; ++i) {
            ComPtr<IMMDevice> d;
            if (FAILED(devices->Item(i, &d))) continue;
            std::string id = deviceId(d.Get());
            if (id.empty()) continue;
            std::string name = friendlyName(d.Get());
            out.push_back({id, name.empty() ? id : name, id == defaultId});
        }
    } catch (const std::exception&) {
    }
    return out;
}

namespace {

/// The processes owning an active session on any active endpoint of `flow`.
std::set<std::uint32_t> activeSessions(EDataFlow flow) {
    std::set<std::uint32_t> pids;
    try {
        auto e = enumerator();
        ComPtr<IMMDeviceCollection> devices;
        if (FAILED(e->EnumAudioEndpoints(flow, DEVICE_STATE_ACTIVE, &devices))) return pids;
        UINT count = 0;
        devices->GetCount(&count);
        for (UINT i = 0; i < count; ++i) {
            ComPtr<IMMDevice> d;
            ComPtr<IAudioSessionManager2> manager;
            ComPtr<IAudioSessionEnumerator> sessions;
            if (FAILED(devices->Item(i, &d)) ||
                FAILED(d->Activate(__uuidof(IAudioSessionManager2), CLSCTX_ALL, nullptr, reinterpret_cast<void**>(manager.GetAddressOf()))) ||
                FAILED(manager->GetSessionEnumerator(&sessions)))
                continue;
            int n = 0;
            sessions->GetCount(&n);
            for (int k = 0; k < n; ++k) {
                ComPtr<IAudioSessionControl> control;
                ComPtr<IAudioSessionControl2> control2;
                if (FAILED(sessions->GetSession(k, &control)) || FAILED(control.As(&control2))) continue;
                AudioSessionState state;
                DWORD pid = 0;
                if (control2->IsSystemSoundsSession() == S_OK) continue;
                if (FAILED(control2->GetState(&state)) || state != AudioSessionStateActive) continue;
                if (FAILED(control2->GetProcessId(&pid)) || pid == 0) continue;
                pids.insert(pid);
            }
        }
    } catch (const std::exception&) {
    }
    return pids;
}

}  // namespace

std::vector<ProcessInfo> liveProcesses() {
    Com com;
    auto playing = activeSessions(eRender);
    auto capturing = activeSessions(eCapture);
    std::vector<ProcessInfo> out;
    for (const auto& [pid, info] : snapshot())
        out.push_back({pid, info.first, info.second, playing.count(pid) > 0, capturing.count(pid) > 0});
    return out;
}

std::set<std::uint32_t> liveMicHolders() {
    auto processes = liveProcesses();
    std::uint32_t parent = 0;
    for (const auto& p : processes)
        if (p.pid == GetCurrentProcessId()) parent = p.parentPid;
    return micHolders(processes, {GetCurrentProcessId(), parent}, parent);
}

std::optional<std::string> displayName(const std::string& exe, const std::vector<ProcessInfo>& processes) {
    auto root = rootOf(processes, exe);
    if (!root) return std::nullopt;
    HANDLE process = OpenProcess(PROCESS_QUERY_LIMITED_INFORMATION, FALSE, *root);
    if (!process) return std::nullopt;
    wchar_t path[MAX_PATH * 2];
    DWORD size = static_cast<DWORD>(std::size(path));
    BOOL ok = QueryFullProcessImageNameW(process, 0, path, &size);
    CloseHandle(process);
    if (!ok) return std::nullopt;
    DWORD handle = 0;
    DWORD bytes = GetFileVersionInfoSizeW(path, &handle);
    if (!bytes) return std::nullopt;
    std::vector<std::uint8_t> data(bytes);
    if (!GetFileVersionInfoW(path, 0, bytes, data.data())) return std::nullopt;
    struct Translation {
        WORD language, codepage;
    }* translations = nullptr;
    UINT length = 0;
    if (!VerQueryValueW(data.data(), L"\\VarFileInfo\\Translation", reinterpret_cast<void**>(&translations), &length) || length < sizeof(Translation))
        return std::nullopt;
    wchar_t key[64];
    swprintf_s(key, L"\\StringFileInfo\\%04x%04x\\FileDescription", translations[0].language, translations[0].codepage);
    wchar_t* text = nullptr;
    if (!VerQueryValueW(data.data(), key, reinterpret_cast<void**>(&text), &length) || length == 0 || !text) return std::nullopt;
    std::string name = utf8(text);
    if (name.empty()) return std::nullopt;
    return name;
}

std::vector<ControlMessage::Source> liveSources() {
    auto processes = liveProcesses();
    std::set<std::uint32_t> excluding{GetCurrentProcessId(), parentPid()};
    return groupSources(processes, excluding, [&](const std::string& exe) { return displayName(exe, processes); });
}

/// One channel's capture: an initialized client, its event, and the thread that drains it.
struct WasapiCapture::Stream {
    AudioFrame::Channel channel = AudioFrame::Channel::Call;
    ComPtr<IAudioClient> client;
    ComPtr<IAudioCaptureClient> capture;
    HANDLE event = nullptr;
    WORD channels = 2;
    bool isFloat = true;
    OnAudio onAudio;
    std::atomic<bool> stopping{false};
    std::thread thread;
    std::string error;

    ~Stream() {
        if (event) CloseHandle(event);
    }

    /// Initializes the client for 48 kHz, float if the engine converts to it, else 16-bit PCM.
    void initialize(DWORD flags, WORD wantChannels, const std::string& what, const char* permission) {
        channels = wantChannels;
        WAVEFORMATEX f = floatFormat(channels);
        HRESULT hr = client->Initialize(AUDCLNT_SHAREMODE_SHARED, flags | AUDCLNT_STREAMFLAGS_EVENTCALLBACK | AUDCLNT_STREAMFLAGS_AUTOCONVERTPCM |
                                                                       AUDCLNT_STREAMFLAGS_SRC_DEFAULT_QUALITY,
                                        kBuffer, 0, &f, nullptr);
        if (FAILED(hr) && hr != E_ACCESSDENIED) {
            f = pcm16Format(channels);
            isFloat = false;
            hr = client->Initialize(AUDCLNT_SHAREMODE_SHARED, flags | AUDCLNT_STREAMFLAGS_EVENTCALLBACK, kBuffer, 0, &f, nullptr);
        }
        check(hr, what + ": Initialize", permission);
        event = CreateEventW(nullptr, FALSE, FALSE, nullptr);
        check(client->SetEventHandle(event), what + ": SetEventHandle");
        check(client->GetService(IID_PPV_ARGS(&capture)), what + ": GetService");
    }

    void begin(OnAudio callback) {
        onAudio = std::move(callback);
        check(client->Start(), "Start");
        thread = std::thread([this] { run(); });
    }

    void end() {
        stopping = true;
        if (event) SetEvent(event);
        if (thread.joinable()) thread.join();
        if (client) client->Stop();
    }

    void run() {
        Com com;
        DWORD task = 0;
        HANDLE mmcss = AvSetMmThreadCharacteristicsW(L"Audio", &task);
        std::uint64_t next = 0;
        bool havePrevious = false;
        std::uint64_t previousEnd = 0;  // 100 ns QPC units: where the last packet ended
        while (!stopping) {
            WaitForSingleObject(event, 100);
            if (stopping) break;
            UINT32 packet = 0;
            while (!stopping && SUCCEEDED(capture->GetNextPacketSize(&packet)) && packet > 0) {
                BYTE* data = nullptr;
                UINT32 frames = 0;
                DWORD flags = 0;
                UINT64 position = 0;
                UINT64 qpc = 0;
                if (FAILED(capture->GetBuffer(&data, &frames, &flags, &position, &qpc))) break;
                AudioFrame f;
                f.channel = channel;
                f.sampleRate = kRate;
                f.channels = channels;
                f.samples.assign(static_cast<std::size_t>(frames) * channels, 0.0f);
                if (!(flags & AUDCLNT_BUFFERFLAGS_SILENT) && data) {
                    if (isFloat) {
                        std::memcpy(f.samples.data(), data, f.samples.size() * sizeof(float));
                    } else {
                        auto pcm = reinterpret_cast<const std::int16_t*>(data);
                        for (std::size_t i = 0; i < f.samples.size(); ++i) f.samples[i] = pcm[i] / 32768.0f;
                    }
                }
                // Lost audio is a gap: the sample counter moves past it by the host time it lost, so the app
                // records it as a gap and never closes it up. The engine flags a discontinuity, but process
                // loopback was seen to drop packets without one (B-66), so a packet that starts more than
                // 2 ms after the last one ended is a gap whatever its flags say.
                if (havePrevious && qpc > previousEnd + 20'000) {
                    next += (qpc - previousEnd) * kRate / 10'000'000;
                }
                f.firstSample = next;
                f.hostTimeNanos = qpc * 100;
                capture->ReleaseBuffer(frames);
                next += frames;
                previousEnd = qpc + static_cast<std::uint64_t>(frames) * 10'000'000 / kRate;
                havePrevious = true;
                if (onAudio && !f.samples.empty()) onAudio(f);
            }
        }
        if (mmcss) AvRevertMmThreadCharacteristics(mmcss);
    }
};

namespace {

std::unique_ptr<WasapiCapture::Stream> openMicrophone(const std::string& microphone) {
    auto s = std::make_unique<WasapiCapture::Stream>();
    s->channel = AudioFrame::Channel::Microphone;
    auto e = enumerator();
    ComPtr<IMMDevice> device;
    if (microphone == "default") {
        check(e->GetDefaultAudioEndpoint(eCapture, eConsole, &device), "the default microphone");
    } else {
        check(e->GetDevice(wide(microphone).c_str(), &device), "the microphone " + microphone);
    }
    check(device->Activate(__uuidof(IAudioClient), CLSCTX_ALL, nullptr, reinterpret_cast<void**>(s->client.GetAddressOf())), "the microphone",
          "Microphone");
    WAVEFORMATEX* mix = nullptr;
    WORD channels = 1;
    if (SUCCEEDED(s->client->GetMixFormat(&mix)) && mix) {
        channels = mix->nChannels;
        CoTaskMemFree(mix);
    }
    trace("microphone " + microphone + ": " + std::to_string(channels) + " ch");
    s->initialize(0, channels, "the microphone", "Microphone");
    return s;
}

/// Process loopback: `include` captures the target's tree, otherwise everything but it.
std::unique_ptr<WasapiCapture::Stream> openProcessLoopback(std::uint32_t pid, bool include) {
    auto s = std::make_unique<WasapiCapture::Stream>();
    s->channel = AudioFrame::Channel::Call;
    AUDIOCLIENT_ACTIVATION_PARAMS params{};
    params.ActivationType = AUDIOCLIENT_ACTIVATION_TYPE_PROCESS_LOOPBACK;
    params.ProcessLoopbackParams.TargetProcessId = pid;
    params.ProcessLoopbackParams.ProcessLoopbackMode =
        include ? PROCESS_LOOPBACK_MODE_INCLUDE_TARGET_PROCESS_TREE : PROCESS_LOOPBACK_MODE_EXCLUDE_TARGET_PROCESS_TREE;
    PROPVARIANT pv{};
    pv.vt = VT_BLOB;
    pv.blob.cbSize = sizeof params;
    pv.blob.pBlobData = reinterpret_cast<BYTE*>(&params);
    auto handler = Microsoft::WRL::Make<Activation>();
    ComPtr<IActivateAudioInterfaceAsyncOperation> operation;
    trace(std::string("process loopback ") + (include ? "including" : "excluding") + " pid " + std::to_string(pid));
    check(ActivateAudioInterfaceAsync(VIRTUAL_AUDIO_DEVICE_PROCESS_LOOPBACK, __uuidof(IAudioClient), &pv, handler.Get(), &operation),
          "process loopback");
    if (WaitForSingleObject(handler->done, 10'000) != WAIT_OBJECT_0) throw CaptureError("process loopback: no answer in 10 s");
    HRESULT result = E_FAIL;
    ComPtr<IUnknown> unknown;
    check(operation->GetActivateResult(&result, &unknown), "process loopback");
    check(result, "process loopback for pid " + std::to_string(pid));
    check(unknown.As(&s->client), "process loopback: IAudioClient");
    s->initialize(AUDCLNT_STREAMFLAGS_LOOPBACK, 2, "process loopback", nullptr);
    return s;
}

}  // namespace

/// The system's default devices changing under a recording: `deviceChanged`.
struct WasapiCapture::Notifications final : IMMNotificationClient {
    std::atomic<ULONG> refs{1};
    OnDeviceChanged onDevice;
    ComPtr<IMMDeviceEnumerator> enumerator;

    ULONG STDMETHODCALLTYPE AddRef() override { return ++refs; }
    ULONG STDMETHODCALLTYPE Release() override {
        ULONG n = --refs;
        if (n == 0) delete this;
        return n;
    }
    HRESULT STDMETHODCALLTYPE QueryInterface(REFIID riid, void** out) override {
        if (riid == __uuidof(IUnknown) || riid == __uuidof(IMMNotificationClient)) {
            *out = static_cast<IMMNotificationClient*>(this);
            AddRef();
            return S_OK;
        }
        *out = nullptr;
        return E_NOINTERFACE;
    }
    HRESULT STDMETHODCALLTYPE OnDefaultDeviceChanged(EDataFlow flow, ERole role, LPCWSTR) override {
        if (role == eConsole && onDevice) onDevice(flow == eRender ? "output" : "input");
        return S_OK;
    }
    HRESULT STDMETHODCALLTYPE OnDeviceStateChanged(LPCWSTR, DWORD) override { return S_OK; }
    HRESULT STDMETHODCALLTYPE OnDeviceAdded(LPCWSTR) override { return S_OK; }
    HRESULT STDMETHODCALLTYPE OnDeviceRemoved(LPCWSTR) override { return S_OK; }
    HRESULT STDMETHODCALLTYPE OnPropertyValueChanged(LPCWSTR, const PROPERTYKEY) override { return S_OK; }
};

WasapiCapture::WasapiCapture() = default;

WasapiCapture::~WasapiCapture() { stop(); }

void WasapiCapture::start(const CaptureSource& source, const std::string& microphone, OnAudio onAudio, OnDeviceChanged onDevice) {
    std::unique_ptr<Stream> call;
    if (source.kind == CaptureSource::Kind::App) {
        auto root = rootOf(liveProcesses(), source.app);
        if (!root) throw CaptureError("no process runs " + source.app);
        call = openProcessLoopback(*root, true);
    } else {
        call = openProcessLoopback(parentPid(), false);
    }
    auto mic = openMicrophone(microphone);
    call->begin(onAudio);
    try {
        mic->begin(onAudio);
    } catch (...) {
        call->end();
        throw;
    }
    streams_.push_back(std::move(call));
    streams_.push_back(std::move(mic));

    auto n = new Notifications();
    n->onDevice = std::move(onDevice);
    try {
        n->enumerator = enumerator();
        n->enumerator->RegisterEndpointNotificationCallback(n);
        notifications_ = n;
    } catch (...) {
        n->Release();
    }
}

void WasapiCapture::monitor(const std::string& microphone, OnAudio onAudio) {
    auto mic = openMicrophone(microphone);
    mic->begin(std::move(onAudio));
    streams_.push_back(std::move(mic));
}

void WasapiCapture::stop() {
    if (notifications_) {
        auto n = static_cast<Notifications*>(notifications_);
        n->enumerator->UnregisterEndpointNotificationCallback(n);
        n->Release();
        notifications_ = nullptr;
    }
    for (auto& s : streams_) s->end();
    streams_.clear();
}

}  // namespace pisar
