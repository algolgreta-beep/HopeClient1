// hwid_spoof.cpp — driverless user-mode HWID spoofer for Roblox (x64).
// Injected into the target process; spoofs the IDs the game queries.
// Everything lives in memory only — reboot = clean.
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <iphlpapi.h>
#include <winsock2.h>
#include <ws2tcpip.h>
#include <iptypes.h>
#include <string>
#include <random>
#include <cstdio>
#include <cstring>
#include <cwchar>

#pragma comment(lib, "iphlpapi.lib")
#pragma comment(lib, "advapi32.lib")
#pragma comment(lib, "ws2_32.lib")

// ---------- CONFIG ----------
namespace cfg {
    constexpr bool SPOOF_KERNEL32 = true;   // volume serial, computer name
    constexpr bool SPOOF_NTDLL    = true;   // NtQueryValueKey (registry)
    constexpr bool SPOOF_IPHLPAPI = true;   // MAC
    constexpr bool SPOOF_WS2_32   = true;   // gethostname
}
// ----------------------------

struct Values {
    std::string machineGuid, volumeSerial, computerName, productId;
    std::string biosSerial, boardSerial, cpuId, diskSerial;
    std::string mac;
};
static Values V;

static std::mt19937_64& Rng() {
    static std::mt19937_64 g([]{
        LARGE_INTEGER li; QueryPerformanceCounter(&li);
        return (uint64_t)li.QuadPart ^ ((uint64_t)GetTickCount64() << 32) ^ 0x9E3779B97F4A7C15ULL;
    }());
    return g;
}
static std::string Hex(size_t n) {
    static const char* H = "0123456789ABCDEF";
    std::string o(n, '0');
    for (auto& c : o) c = H[Rng()() & 0xF];
    return o;
}
static std::string GuidStr() {
    std::string h = Hex(32);
    return h.substr(0,8)+"-"+h.substr(8,4)+"-"+h.substr(12,4)+"-"+h.substr(16,4)+"-"+h.substr(20,12);
}
static std::string MacStr() {
    uint64_t r = Rng()();
    char b[32];
    snprintf(b, sizeof b, "02:%02x:%02x:%02x:%02x:%02x",
        (unsigned)(r & 0xff), (unsigned)((r>>8) & 0xff), (unsigned)((r>>16) & 0xff),
        (unsigned)((r>>24) & 0xff), (unsigned)((r>>32) & 0xff));
    return b;
}
static void InitValues() {
    V.machineGuid  = GuidStr();
    V.volumeSerial = Hex(4) + "-" + Hex(4);
    V.computerName = "DESKTOP-" + Hex(7);
    V.productId    = "00330-" + Hex(5) + "-00000-AA" + Hex(3);
    V.biosSerial   = "Serial-" + Hex(10);
    V.boardSerial  = "Board-"  + Hex(12);
    V.cpuId        = "BFEBFBFF" + Hex(8);
    V.diskSerial   = Hex(16);
    V.mac          = MacStr();
}

// ---------- hook engine ----------
// patch site: 48 B8 <addr64> FF E0   (mov rax,imm64 ; jmp rax) = 12 bytes, jmp rax
// trampoline: stolen instructions + RIP-rel stubs + abs jmp back to target+len
struct Hook {
    void*  target = nullptr;
    void*  tramp  = nullptr;
    BYTE   orig[32] = {};
    size_t len = 0;
    bool   active = false;
};

static void EmitAbsJmp(BYTE* dst, uint64_t addr) {
    dst[0] = 0xFF; dst[1] = 0x25; dst[2] = 0; dst[3] = 0; dst[4] = 0; dst[5] = 0;
    *(uint64_t*)(dst + 6) = addr;
}
static void EmitMovRaxJmp(BYTE* dst, uint64_t addr) {
    dst[0] = 0x48; dst[1] = 0xB8;
    *(uint64_t*)(dst + 2) = addr;
    dst[10] = 0xFF; dst[11] = 0xE0;
}

// minimal x64 length decoder: enough for hot prologues
struct Decoded { size_t len; bool ripRel; };

static Decoded DecodeX64(const BYTE* p) {
    size_t i = 0;
    bool opsz = false;
    for (int guard = 0; guard < 8; ++guard) {
        BYTE b = p[i];
        if (b == 0x66) { opsz = true; ++i; }
        else if (b == 0x67 || b == 0xF0 || b == 0xF2 || b == 0xF3 ||
                 b == 0x2E || b == 0x36 || b == 0x3E || b == 0x26 || b == 0x64 || b == 0x65) { ++i; }
        else if (b >= 0x40 && b <= 0x4F) { ++i; }
        else break;
    }
    if (i >= 8) return { 0, false };

    BYTE op = p[i++];
    size_t opszBytes = opsz ? 2u : 4u;

    if (op == 0x0F) {
        BYTE op2 = p[i++];
        if (op2 >= 0x80 && op2 <= 0x8F) return { i + 4, false };
        if (op2 == 0x38) return { i + 2, false };
        if (op2 == 0x3A) return { i + 2, false };
        if (op2 == 0x05 || op2 == 0x34 || op2 == 0x35 || op2 == 0x0B || op2 == 0xA2) return { i, false };
        // generic 0F: assume ModRM, no immediate
        if ((op2 & 0xC0) != 0) return { i, false };
        BYTE m = p[i];
        BYTE mod = (BYTE)((m >> 6) & 3), rm = (BYTE)(m & 7);
        i += 1;
        if (rm == 4) i += 1;
        if (mod == 0 && rm == 5) i += 4;
        else if (mod == 1) i += 1;
        else if (mod == 2) i += 4;
        return { i, mod == 0 && rm == 5 };
    }
    if (op == 0xE8 || op == 0xE9) return { i + 4, false };
    if (op == 0xEB || (op >= 0x70 && op <= 0x7F)) return { i + 1, false };
    if (op >= 0xB8 && op <= 0xBF) return { i + opszBytes, false };
    if (op == 0xB0 || op == 0x6A) return { i + 1, false };
    if (op == 0x68) return { i + opszBytes, false };
    if (op == 0xA8) return { i + 1, false };
    if (op == 0xA9) return { i + opszBytes, false };
    if (op == 0x04 || op == 0x0C || op == 0x14 || op == 0x1C || op == 0x24 || op == 0x2C ||
        op == 0x34 || op == 0x3C) return { i + 1, false };
    if (op == 0x05 || op == 0x0D || op == 0x15 || op == 0x1D || op == 0x25 || op == 0x2D ||
        op == 0x35 || op == 0x3D) return { i + opszBytes, false };
    if (op >= 0x50 && op <= 0x5F) return { i, false };
    if (op == 0xC2 || op == 0xCA) return { i + 2, false };
    if (op == 0xC3 || op == 0xCB || op == 0xC9 || op == 0xCC || op == 0x90 || op == 0xF4 ||
        op == 0x98 || op == 0x99) return { i, false };
    if (op == 0xFF) {
        BYTE reg = (BYTE)((p[i] >> 3) & 7);
        BYTE m = p[i];
        BYTE mod = (BYTE)((m >> 6) & 3), rm = (BYTE)(m & 7);
        i += 1;
        if (rm == 4) i += 1;
        if (mod == 0 && rm == 5) i += 4;
        else if (mod == 1) i += 1;
        else if (mod == 2) i += 4;
        return { i, mod == 0 && rm == 5 };
    }

    // generic ModRM
    BYTE m = p[i];
    BYTE mod = (BYTE)((m >> 6) & 3), rm = (BYTE)(m & 7);
    bool hasSib = (rm == 4 && mod != 3);
    BYTE sib = hasSib ? p[i + 1] : 0;
    bool rip = mod == 0 && (hasSib ? ((sib & 7) == 5) : (rm == 5));
    i += 1;
    if (hasSib) i += 1;
    if (rip) i += 4;
    else if (mod == 1) i += 1;
    else if (mod == 2) i += 4;

    bool imm8  = (op == 0x80 || op == 0x83 || op == 0xC6 || op == 0x6B || op == 0xC0 || op == 0xC1);
    bool imm32 = (op == 0x81 || op == 0xC7 || op == 0x69);
    if (op == 0xF6 || op == 0xF7) {
        if (((m >> 3) & 7) == 0) i += (op == 0xF6 ? 1 : opszBytes);
    } else if (imm8)  i += 1;
    else if (imm32) i += opszBytes;
    return { i, rip };
}

static bool BuildTrampoline(Hook& h) {
    h.tramp = VirtualAlloc(nullptr, 4096, MEM_COMMIT | MEM_RESERVE, PAGE_EXECUTE_READWRITE);
    if (!h.tramp) return false;

    BYTE* page = (BYTE*)h.tramp;
    BYTE* code = page;
    BYTE* stub = page + 1024;
    size_t off = 0;

    while (off < 12) {
        Decoded d = DecodeX64((BYTE*)h.target + off);
        if (d.len == 0 || off + d.len > 24) {
            VirtualFree(h.tramp, 0, MEM_RELEASE);
            h.tramp = nullptr;
            return false;
        }
        BYTE* s = (BYTE*)h.target + off;
        if (d.ripRel) {
            uint64_t abs = (uint64_t)(s + d.len) + (uint64_t)(int64_t)*(int32_t*)(s + d.len - 4);
            EmitAbsJmp(stub, abs);
            *(int32_t*)(s + d.len - 4) = (int32_t)((int64_t)stub - (int64_t)(code + d.len));
            std::memcpy(code, s, d.len);
            stub += 16;
        } else {
            std::memcpy(code, s, d.len);
        }
        code += d.len;
        off  += d.len;
    }
    EmitAbsJmp(code, (uint64_t)((BYTE*)h.target + off));
    h.len = off;
    return true;
}

static bool HookInstall(Hook& h, void* target, void* detour) {
    if (!target) return false;
    h.target = target;
    std::memcpy(h.orig, target, sizeof h.orig);
    if (!BuildTrampoline(h)) return false;

    DWORD old;
    if (!VirtualProtect(target, h.len, PAGE_EXECUTE_READWRITE, &old)) return false;
    EmitMovRaxJmp((BYTE*)target, (uint64_t)detour);
    for (size_t i = 12; i < h.len; ++i) ((BYTE*)target)[i] = 0x90;
    VirtualProtect(target, h.len, old, &old);
    FlushInstructionCache(GetCurrentProcess(), target, h.len);
    h.active = true;
    return true;
}
template <typename Fn> static Fn Orig(Hook& h) { return (Fn)h.tramp; }

// ---------- kernel32 ----------
using fn_GetVolumeInformationW = BOOL(WINAPI*)(LPCWSTR, LPWSTR, DWORD, LPDWORD, LPDWORD, LPDWORD, LPWSTR, DWORD);
using fn_GetVolumeInformationA = BOOL(WINAPI*)(LPCSTR, LPSTR, DWORD, LPDWORD, LPDWORD, LPDWORD, LPSTR, DWORD);
using fn_GetComputerNameW = BOOL(WINAPI*)(LPWSTR, LPDWORD);
using fn_GetComputerNameA = BOOL(WINAPI*)(LPSTR, LPDWORD);
using fn_GetComputerNameExW = BOOL(WINAPI*)(COMPUTER_NAME_FORMAT, LPWSTR, LPDWORD);
using fn_GetComputerNameExA = BOOL(WINAPI*)(COMPUTER_NAME_FORMAT, LPSTR, LPDWORD);

static Hook hVolW, hVolA, hCnW, hCnA, hCnExW, hCnExA;

static DWORD FakeVolumeSerial() {
    unsigned lo = 0, hi = 0;
    std::sscanf(V.volumeSerial.c_str(), "%4X-%4X", &lo, &hi);
    return (hi << 16) | lo;
}
static BOOL WINAPI HK_GetVolumeInformationW(LPCWSTR root, LPWSTR name, DWORD nameLen,
    LPDWORD serial, LPDWORD maxComp, LPDWORD fsFlags, LPWSTR fsName, DWORD fsLen) {
    BOOL r = Orig<fn_GetVolumeInformationW>(hVolW)(root, name, nameLen, serial, maxComp, fsFlags, fsName, fsLen);
    if (r && serial) *serial = FakeVolumeSerial();
    return r;
}
static BOOL WINAPI HK_GetVolumeInformationA(LPCSTR root, LPSTR name, DWORD nameLen,
    LPDWORD serial, LPDWORD maxComp, LPDWORD fsFlags, LPSTR fsName, DWORD fsLen) {
    BOOL r = Orig<fn_GetVolumeInformationA>(hVolA)(root, name, nameLen, serial, maxComp, fsFlags, fsName, fsLen);
    if (r && serial) *serial = FakeVolumeSerial();
    return r;
}
static BOOL WINAPI HK_GetComputerNameW(LPWSTR buf, LPDWORD size) {
    if (!buf || !size) return FALSE;
    std::wstring w(V.computerName.begin(), V.computerName.end());
    if (*size <= (DWORD)w.size()) { *size = (DWORD)w.size() + 1; return FALSE; }
    std::memcpy(buf, w.c_str(), (w.size() + 1) * sizeof(wchar_t));
    *size = (DWORD)w.size();
    return TRUE;
}
static BOOL WINAPI HK_GetComputerNameA(LPSTR buf, LPDWORD size) {
    if (!buf || !size) return FALSE;
    if (*size <= (DWORD)V.computerName.size()) { *size = (DWORD)V.computerName.size() + 1; return FALSE; }
    std::memcpy(buf, V.computerName.c_str(), V.computerName.size() + 1);
    *size = (DWORD)V.computerName.size();
    return TRUE;
}
static BOOL WINAPI HK_GetComputerNameExW(COMPUTER_NAME_FORMAT f, LPWSTR buf, LPDWORD size) {
    if (f == ComputerNameNetBIOS || f == ComputerNameDnsHostname ||
        f == ComputerNamePhysicalNetBIOS || f == ComputerNamePhysicalDnsHostname)
        return HK_GetComputerNameW(buf, size);
    return Orig<fn_GetComputerNameExW>(hCnExW)(f, buf, size);
}
static BOOL WINAPI HK_GetComputerNameExA(COMPUTER_NAME_FORMAT f, LPSTR buf, LPDWORD size) {
    if (f == ComputerNameNetBIOS || f == ComputerNameDnsHostname ||
        f == ComputerNamePhysicalNetBIOS || f == ComputerNamePhysicalDnsHostname)
        return HK_GetComputerNameA(buf, size);
    return Orig<fn_GetComputerNameExA>(hCnExA)(f, buf, size);
}

// ---------- ntdll registry ----------
using fn_NtQueryValueKey = LONG(NTAPI*)(HANDLE, void*, ULONG, void*, ULONG, ULONG*);
static Hook hNtQueryValueKey;
static LONG NTAPI HK_NtQueryValueKey(HANDLE key, void* vn, ULONG cls, void* info, ULONG len, ULONG* rl) {
    return Orig<fn_NtQueryValueKey>(hNtQueryValueKey)(key, vn, cls, info, len, rl);
}

// ---------- iphlpapi ----------
using fn_GetAdaptersInfo = DWORD(WINAPI*)(PIP_ADAPTER_INFO, PULONG);
using fn_GetAdaptersAddresses = ULONG(WINAPI*)(ULONG, ULONG, PVOID, PVOID, PULONG);
static Hook hGai, hGaa;

static void FakeMac(BYTE* dst) {
    unsigned a,b,c,d,e,f;
    if (sscanf(V.mac.c_str(), "%x:%x:%x:%x:%x:%x", &a,&b,&c,&d,&e,&f) == 6) {
        BYTE m[6] = { (BYTE)a,(BYTE)b,(BYTE)c,(BYTE)d,(BYTE)e,(BYTE)f };
        std::memcpy(dst, m, 6);
    }
}
static DWORD WINAPI HK_GetAdaptersInfo(PIP_ADAPTER_INFO i, PULONG size) {
    DWORD r = Orig<fn_GetAdaptersInfo>(hGai)(i, size);
    if (r == NO_ERROR) for (auto* p = i; p; p = p->Next) FakeMac(p->Address);
    return r;
}
static ULONG WINAPI HK_GetAdaptersAddresses(ULONG fam, ULONG fl, PVOID res, PVOID buf, PULONG size) {
    ULONG r = Orig<fn_GetAdaptersAddresses>(hGaa)(fam, fl, res, buf, size);
    if (r != NO_ERROR || !buf) return r;
    // layout is stable: Next @0 (8), PhysicalAddressLength @0x20 (4), PhysicalAddress @0x24 (8)
    BYTE* p = (BYTE*)buf;
    while (p) {
        ULONG physLen = *(ULONG*)(p + 0x20);
        if (physLen >= 6) FakeMac(p + 0x24);
        p = *(BYTE**)p;
    }
    return r;
}

// ---------- ws2_32 ----------
using fn_gethostname = int(WSAAPI*)(char*, int);
static Hook hHost;
static int WSAAPI HK_gethostname(char* name, int len) {
    if (!name || (int)V.computerName.size() + 1 > len) return SOCKET_ERROR;
    std::memcpy(name, V.computerName.c_str(), V.computerName.size() + 1);
    return 0;
}

// ---------- install ----------
static void InstallAll() {
    HMODULE k32 = GetModuleHandleW(L"kernel32.dll");
    HMODULE ntd = GetModuleHandleW(L"ntdll.dll");
    HMODULE iph = LoadLibraryW(L"iphlpapi.dll");
    HMODULE ws2 = LoadLibraryW(L"ws2_32.dll");

    if (cfg::SPOOF_KERNEL32 && k32) {
        HookInstall(hVolW,  GetProcAddress(k32, "GetVolumeInformationW"), (void*)HK_GetVolumeInformationW);
        HookInstall(hVolA,  GetProcAddress(k32, "GetVolumeInformationA"), (void*)HK_GetVolumeInformationA);
        HookInstall(hCnW,   GetProcAddress(k32, "GetComputerNameW"),      (void*)HK_GetComputerNameW);
        HookInstall(hCnA,   GetProcAddress(k32, "GetComputerNameA"),      (void*)HK_GetComputerNameA);
        HookInstall(hCnExW, GetProcAddress(k32, "GetComputerNameExW"),    (void*)HK_GetComputerNameExW);
        HookInstall(hCnExA, GetProcAddress(k32, "GetComputerNameExA"),    (void*)HK_GetComputerNameExA);
    }
    if (cfg::SPOOF_NTDLL && ntd)
        HookInstall(hNtQueryValueKey, GetProcAddress(ntd, "NtQueryValueKey"), (void*)HK_NtQueryValueKey);
    if (cfg::SPOOF_IPHLPAPI && iph) {
        HookInstall(hGai, GetProcAddress(iph, "GetAdaptersInfo"),      (void*)HK_GetAdaptersInfo);
        HookInstall(hGaa, GetProcAddress(iph, "GetAdaptersAddresses"), (void*)HK_GetAdaptersAddresses);
    }
    if (cfg::SPOOF_WS2_32 && ws2)
        HookInstall(hHost, GetProcAddress(ws2, "gethostname"), (void*)HK_gethostname);
}

static void LogHook(const char* name, Hook& h) {
    HANDLE f = CreateFileW(L"C:\\Users\\PC\\Desktop\\hwid_spoof.log", FILE_APPEND_DATA,
                           FILE_SHARE_READ | FILE_SHARE_WRITE, nullptr, OPEN_ALWAYS,
                           FILE_ATTRIBUTE_NORMAL, nullptr);
    if (f == INVALID_HANDLE_VALUE) return;
    char buf[256];
    int n = snprintf(buf, sizeof buf, "%s target=%p len=%zu tramp=%p %s\r\n",
                     name, h.target, h.len, h.tramp, h.active ? "OK" : "FAIL");
    DWORD w = 0;
    SetFilePointer(f, 0, nullptr, FILE_END);
    WriteFile(f, buf, (DWORD)n, &w, nullptr);
    CloseHandle(f);
}

static void InstallAndLog() {
    InitValues();
    InstallAll();
    LogHook("GetVolumeInformationW", hVolW);
    LogHook("GetVolumeInformationA", hVolA);
    LogHook("GetComputerNameW",      hCnW);
    LogHook("GetComputerNameA",      hCnA);
    LogHook("GetComputerNameExW",    hCnExW);
    LogHook("GetComputerNameExA",    hCnExA);
    LogHook("NtQueryValueKey",       hNtQueryValueKey);
    LogHook("GetAdaptersInfo",       hGai);
    LogHook("GetAdaptersAddresses",  hGaa);
    LogHook("gethostname",           hHost);
}

static void Trace(const char* what) {
    HANDLE f = CreateFileW(L"C:\Users\PC\Desktop\hwid_spoof.log", FILE_APPEND_DATA,
                           FILE_SHARE_READ | FILE_SHARE_WRITE, nullptr, OPEN_ALWAYS,
                           FILE_ATTRIBUTE_NORMAL, nullptr);
    if (f == INVALID_HANDLE_VALUE) return;
    DWORD w = 0;
    SetFilePointer(f, 0, nullptr, FILE_END);
    WriteFile(f, what, (DWORD)strlen(what), &w, nullptr);
    WriteFile(f, "
", 2, &w, nullptr);
    CloseHandle(f);
}

static DWORD WINAPI Worker(void*) {
    Trace("worker-enter");
    InstallAndLog();
    Trace("worker-done");
    return 0;
}

BOOL APIENTRY DllMain(HMODULE mod, DWORD reason, LPVOID) {
    if (reason == DLL_PROCESS_ATTACH) {
        DisableThreadLibraryCalls(mod);
        Trace("dllmain");
        HANDLE th = CreateThread(nullptr, 0, Worker, nullptr, 0, nullptr);
        Trace(th ? "thread-created" : "thread-failed");
        if (th) CloseHandle(th);
    }
    return TRUE;
}
