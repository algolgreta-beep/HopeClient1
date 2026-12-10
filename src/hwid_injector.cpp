// hwid_injector.cpp — injects hwid_spoof.dll into a target process.
// Build: MSVC x64. Run as Administrator BEFORE the game starts.
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <tlhelp32.h>
#include <string>
#include <cstdio>

#pragma comment(lib, "advapi32.lib")

static DWORD FindPid(const wchar_t* name) {
    HANDLE snap = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snap == INVALID_HANDLE_VALUE) return 0;
    PROCESSENTRY32W pe{ sizeof(pe) };
    DWORD pid = 0;
    if (Process32FirstW(snap, &pe)) {
        do {
            if (_wcsicmp(pe.szExeFile, name) == 0) { pid = pe.th32ProcessID; break; }
        } while (Process32NextW(snap, &pe));
    }
    CloseHandle(snap);
    return pid;
}

static bool EnablePrivilege(const wchar_t* priv) {
    HANDLE tok; if (!OpenProcessToken(GetCurrentProcess(), TOKEN_ADJUST_PRIVILEGES | TOKEN_QUERY, &tok)) return false;
    TOKEN_PRIVILEGES tp{}; tp.PrivilegeCount = 1;
    if (!LookupPrivilegeValueW(nullptr, priv, &tp.Privileges[0].Luid)) { CloseHandle(tok); return false; }
    tp.Privileges[0].Attributes = SE_PRIVILEGE_ENABLED;
    BOOL ok = AdjustTokenPrivileges(tok, FALSE, &tp, 0, nullptr, nullptr);
    CloseHandle(tok);
    return ok && GetLastError() == ERROR_SUCCESS;
}

static bool Inject(DWORD pid, const wchar_t* dllPath) {
    HANDLE ph = OpenProcess(PROCESS_CREATE_THREAD | PROCESS_QUERY_INFORMATION |
                            PROCESS_VM_OPERATION | PROCESS_VM_WRITE | PROCESS_VM_READ,
                            FALSE, pid);
    if (!ph) return false;

    SIZE_T bytes = (wcslen(dllPath) + 1) * sizeof(wchar_t);
    void* remote = VirtualAllocEx(ph, nullptr, bytes, MEM_COMMIT | MEM_RESERVE, PAGE_READWRITE);
    if (!remote) { CloseHandle(ph); return false; }
    if (!WriteProcessMemory(ph, remote, dllPath, bytes, nullptr)) { CloseHandle(ph); return false; }

    HMODULE k32 = GetModuleHandleW(L"kernel32.dll");
    void* loadLib = (void*)GetProcAddress(k32, "LoadLibraryW");
    HANDLE th = CreateRemoteThread(ph, nullptr, 0, (LPTHREAD_START_ROUTINE)loadLib, remote, 0, nullptr);
    if (!th) { CloseHandle(ph); return false; }
    WaitForSingleObject(th, 10000);
    CloseHandle(th);
    // keep remote allocation alive: free only after thread ran; leak is fine, process exits with it
    CloseHandle(ph);
    return true;
}

int wmain(int argc, wchar_t** argv) {
    wchar_t self[MAX_PATH]{}, dllPath[MAX_PATH]{};
    GetModuleFileNameW(nullptr, self, MAX_PATH);
    wchar_t* slash = wcsrchr(self, L'\\');
    if (slash) *(slash + 1) = 0;
    wcscpy_s(dllPath, MAX_PATH, self);
    wcscat_s(dllPath, MAX_PATH, L"hwid_spoof.dll");
    if (GetFileAttributesW(dllPath) == INVALID_FILE_ATTRIBUTES) {
        wprintf(L"[-] hwid_spoof.dll not found next to exe\n"); return 1;
    }
    const wchar_t* target = argc > 1 ? argv[1] : L"RobloxPlayerBeta.exe";
    DWORD pid = FindPid(target);
    if (!pid) { wprintf(L"[-] %ls is not running — start it first, or pass exe name as arg\n", target); return 1; }

    EnablePrivilege(SE_DEBUG_NAME);
    wprintf(L"[*] target %ls pid %lu\n", target, pid);
    if (Inject(pid, dllPath)) wprintf(L"[+] injected\n"); else { wprintf(L"[-] injection failed (%lu)\n", GetLastError()); return 1; }
    return 0;
}