// hopeguard.dll — нативная защита лицензии Hope.
//
// Качается с сайта и грузится в клиент через JNI (в jar её нет).
//
// Модель защиты (почему снять одну проверку бесполезно):
//   1. клиент шлёт на сервер {key, hwid};
//   2. сервер проверяет ключ и привязку к машине, собирает AES-ключ, шифрует им «блоб
//      разблокировки» (то, без чего клиент не работает), и кладёт AES-ключ в payload;
//   3. payload подписывается ПРИВАТНЫМ RSA-ключом сервера, которого нет ни у кого;
//   4. DLL проверяет подпись ПУБЛИЧНЫМ ключом (зашит здесь), достаёт AES-ключ и
//      расшифровывает блоб. Без приватного ключа ответ не подделать, без валидного
//      ответа блоб не расшифровать — клиент остаётся заблокированным.
//
// Крипта — только системная (Windows CNG/bcrypt): SHA-256, HMAC, AES-256-GCM, RSA-2048.
// Сеть — WinHTTP. Строки шифруются на этапе компиляции (xorstr.h). Внешних зависимостей нет.

#include <jni.h>
#include <windows.h>
#include <bcrypt.h>
#include <winhttp.h>
#include <intrin.h>
#include <tlhelp32.h>
#include <string>
#include <vector>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include "xorstr.h"

// --- VMProtect SDK: виртуализация/мутация критичных участков + рантайм-проверки.
//     Включается только в защищённой сборке (build-vmp.bat задаёт GUARD_VMP и
//     линкует VMProtectSDK). В обычной сборке макросы — пустышки, DLL собирается
//     без SDK, а упаковщик затем сам виртуализирует помеченные блоки.
#ifdef GUARD_VMP
#include "VMProtectSDK.h"
#else
#define VMProtectBegin(x)               ((void)0)
#define VMProtectBeginVirtualization(x) ((void)0)
#define VMProtectBeginMutation(x)       ((void)0)
#define VMProtectBeginUltra(x)          ((void)0)
#define VMProtectEnd()                  ((void)0)
static inline bool VMProtectIsValidImageCRC()       { return true; }
static inline bool VMProtectIsDebuggerPresent(bool)  { return false; }
#endif

#pragma comment(lib, "bcrypt.lib")
#pragma comment(lib, "winhttp.lib")
#pragma comment(lib, "advapi32.lib")

#ifndef STATUS_SUCCESS
#define STATUS_SUCCESS ((NTSTATUS)0x00000000L)
#endif

namespace {

// ======================================================================= базовое

std::string ver() { return XS("hopeguard/2.0"); }

std::string jstr(JNIEnv* env, jstring s) {
    if (!s) return {};
    const char* c = env->GetStringUTFChars(s, nullptr);
    std::string r(c ? c : "");
    if (c) env->ReleaseStringUTFChars(s, c);
    return r;
}

std::string toHex(const uint8_t* b, size_t n) {
    static const char* h = "0123456789abcdef";
    std::string s;
    s.reserve(n * 2);
    for (size_t i = 0; i < n; ++i) { s.push_back(h[b[i] >> 4]); s.push_back(h[b[i] & 0xF]); }
    return s;
}
std::string toHex(const std::vector<uint8_t>& b) { return toHex(b.data(), b.size()); }

// ----- base64 (для полей payload: aes/iv/tag приходят в base64)
std::vector<uint8_t> base64Decode(const std::string& in) {
    static int8_t T[256];
    static bool init = false;
    if (!init) {
        for (int i = 0; i < 256; ++i) T[i] = -1;
        const char* a = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        for (int i = 0; i < 64; ++i) T[(uint8_t)a[i]] = (int8_t)i;
        T[(uint8_t)'-'] = 62; T[(uint8_t)'_'] = 63; // base64url тоже
        init = true;
    }
    std::vector<uint8_t> out;
    int val = 0, bits = -8;
    for (unsigned char c : in) {
        if (c == '=' || c == '\n' || c == '\r') continue;
        int8_t d = T[c];
        if (d < 0) continue;
        val = (val << 6) | d;
        bits += 6;
        if (bits >= 0) { out.push_back((uint8_t)((val >> bits) & 0xFF)); bits -= 8; }
    }
    return out;
}

// ----- экранирование строки для вставки в JSON (кавычки, слэш, управляющие)
std::string jsonEscape(const std::string& s) {
    std::string o;
    o.reserve(s.size() + 8);
    for (unsigned char c : s) {
        switch (c) {
            case '"': o += "\\\""; break;
            case '\\': o += "\\\\"; break;
            case '\n': o += "\\n"; break;
            case '\r': o += "\\r"; break;
            case '\t': o += "\\t"; break;
            default:
                if (c < 0x20) { char b[8]; sprintf_s(b, "\\u%04x", c); o += b; }
                else o.push_back((char)c);
        }
    }
    return o;
}

// ----- случайные байты (CNG) и hex-строка из них
std::string randomHex(size_t bytes) {
    std::vector<uint8_t> b(bytes);
    BCryptGenRandom(nullptr, b.data(), (ULONG)b.size(), BCRYPT_USE_SYSTEM_PREFERRED_RNG);
    return toHex(b);
}

// ----- текущее время в мс с эпохи Unix (для проверки срока лицензии)
uint64_t nowUnixMs() {
    FILETIME ft;
    GetSystemTimeAsFileTime(&ft);
    uint64_t t = ((uint64_t)ft.dwHighDateTime << 32) | ft.dwLowDateTime; // 100-нс с 1601
    return (t - 116444736000000000ULL) / 10000ULL;
}

// ----- извлечение строкового/числового поля из простого JSON ("field":"...")
std::string jsonString(const std::string& json, const std::string& field) {
    std::string pat = "\"" + field + "\"";
    size_t p = json.find(pat);
    if (p == std::string::npos) return {};
    p = json.find(':', p + pat.size());
    if (p == std::string::npos) return {};
    ++p;
    while (p < json.size() && (json[p] == ' ' || json[p] == '\t')) ++p;
    if (p < json.size() && json[p] == '"') {
        size_t e = json.find('"', ++p);
        if (e == std::string::npos) return {};
        return json.substr(p, e - p);
    }
    size_t e = p;
    while (e < json.size() && json[e] != ',' && json[e] != '}') ++e;
    std::string v = json.substr(p, e - p);
    while (!v.empty() && (v.back() == ' ' || v.back() == '\t')) v.pop_back();
    return v;
}

// ======================================================================= крипта (CNG)

std::vector<uint8_t> sha256(const uint8_t* data, size_t len) {
    std::vector<uint8_t> out(32);
    BCRYPT_ALG_HANDLE alg = nullptr;
    BCRYPT_HASH_HANDLE hash = nullptr;
    if (BCryptOpenAlgorithmProvider(&alg, BCRYPT_SHA256_ALGORITHM, nullptr, 0) != STATUS_SUCCESS) return {};
    if (BCryptCreateHash(alg, &hash, nullptr, 0, nullptr, 0, 0) == STATUS_SUCCESS) {
        BCryptHashData(hash, const_cast<PUCHAR>(data), (ULONG)len, 0);
        BCryptFinishHash(hash, out.data(), (ULONG)out.size(), 0);
        BCryptDestroyHash(hash);
    }
    BCryptCloseAlgorithmProvider(alg, 0);
    return out;
}
std::vector<uint8_t> sha256(const std::string& s) {
    return sha256(reinterpret_cast<const uint8_t*>(s.data()), s.size());
}

std::vector<uint8_t> hmacSha256(const std::vector<uint8_t>& key, const std::string& msg) {
    std::vector<uint8_t> out(32);
    BCRYPT_ALG_HANDLE alg = nullptr;
    BCRYPT_HASH_HANDLE hash = nullptr;
    if (BCryptOpenAlgorithmProvider(&alg, BCRYPT_SHA256_ALGORITHM, nullptr, BCRYPT_ALG_HANDLE_HMAC_FLAG) != STATUS_SUCCESS)
        return {};
    if (BCryptCreateHash(alg, &hash, nullptr, 0, const_cast<PUCHAR>(key.data()), (ULONG)key.size(), 0) == STATUS_SUCCESS) {
        BCryptHashData(hash, (PUCHAR)msg.data(), (ULONG)msg.size(), 0);
        BCryptFinishHash(hash, out.data(), (ULONG)out.size(), 0);
        BCryptDestroyHash(hash);
    }
    BCryptCloseAlgorithmProvider(alg, 0);
    return out;
}

// AES-256-GCM расшифровка. Возвращает false, если тег не сошёлся (подделка/битый ответ).
bool aesGcmDecrypt(const std::vector<uint8_t>& key, const std::vector<uint8_t>& iv,
                   const std::vector<uint8_t>& tag, const std::vector<uint8_t>& ct,
                   std::vector<uint8_t>& out) {
    if (key.size() != 32 || iv.empty() || tag.size() != 16) return false;
    VMProtectBeginMutation("hope_aesgcm");
    BCRYPT_ALG_HANDLE alg = nullptr;
    BCRYPT_KEY_HANDLE k = nullptr;
    bool ok = false;
    if (BCryptOpenAlgorithmProvider(&alg, BCRYPT_AES_ALGORITHM, nullptr, 0) == STATUS_SUCCESS) {
    if (BCryptSetProperty(alg, BCRYPT_CHAINING_MODE, (PUCHAR)BCRYPT_CHAIN_MODE_GCM,
                          sizeof(BCRYPT_CHAIN_MODE_GCM), 0) == STATUS_SUCCESS &&
        BCryptGenerateSymmetricKey(alg, &k, nullptr, 0, (PUCHAR)key.data(), (ULONG)key.size(), 0) == STATUS_SUCCESS) {
        BCRYPT_AUTHENTICATED_CIPHER_MODE_INFO info;
        BCRYPT_INIT_AUTH_MODE_INFO(info);
        info.pbNonce = (PUCHAR)iv.data();
        info.cbNonce = (ULONG)iv.size();
        info.pbTag = (PUCHAR)tag.data();
        info.cbTag = (ULONG)tag.size();
        out.resize(ct.size());
        ULONG done = 0;
        NTSTATUS st = BCryptDecrypt(k, (PUCHAR)ct.data(), (ULONG)ct.size(), &info,
                                    nullptr, 0, out.data(), (ULONG)out.size(), &done, 0);
        if (st == STATUS_SUCCESS) { out.resize(done); ok = true; }
        BCryptDestroyKey(k);
        }
        BCryptCloseAlgorithmProvider(alg, 0);
    }
    VMProtectEnd();
    return ok;
}

// RSA-2048 проверка подписи (PKCS#1 v1.5, SHA-256). Публичный ключ сервера зашит ниже.
const uint8_t RSA_EXPONENT[] = { 0x01, 0x00, 0x01 }; // 65537
const uint8_t RSA_MODULUS[256] = {
    0xb7, 0x48, 0x22, 0x47, 0x21, 0x28, 0x69, 0x3c, 0xb9, 0xcb, 0x3b, 0x28,
    0x7b, 0x77, 0x4d, 0xc8, 0x7b, 0x1e, 0xc3, 0x37, 0xf7, 0x03, 0xdf, 0x25,
    0x05, 0xad, 0x13, 0x37, 0x73, 0x4c, 0xf8, 0x7d, 0x8e, 0x26, 0xe1, 0xff,
    0xa4, 0x5e, 0x96, 0xf4, 0x3a, 0x6e, 0xbe, 0x68, 0x3d, 0x26, 0x62, 0xe4,
    0x4b, 0x24, 0xe8, 0xb4, 0x9c, 0x11, 0x53, 0x5a, 0x5d, 0x4f, 0xd0, 0x71,
    0xda, 0x26, 0xc0, 0xd8, 0x49, 0x6a, 0x2b, 0xbc, 0x1d, 0xcc, 0xba, 0xa0,
    0x2d, 0x38, 0x90, 0xcf, 0x30, 0xe6, 0x5d, 0x0f, 0x49, 0x21, 0xa5, 0x56,
    0xc2, 0xe1, 0x02, 0x0b, 0x7d, 0xd5, 0x0b, 0xb8, 0x2f, 0xef, 0xf5, 0x77,
    0xca, 0x86, 0x92, 0x56, 0x17, 0xf3, 0xcd, 0x8e, 0xe5, 0x75, 0x42, 0x5d,
    0x2a, 0xc7, 0x55, 0x1b, 0x5d, 0xd6, 0x2b, 0xf0, 0x16, 0x22, 0xf5, 0x4c,
    0xff, 0xbe, 0xc0, 0x19, 0x97, 0xab, 0xd5, 0xa9, 0xba, 0x53, 0x38, 0x64,
    0x19, 0x92, 0xc3, 0x89, 0xf6, 0xe7, 0x7d, 0x48, 0x5b, 0x01, 0xda, 0xa6,
    0x07, 0x80, 0x99, 0xd9, 0x86, 0x21, 0x25, 0x6f, 0x5f, 0x5d, 0xec, 0x3d,
    0x23, 0x7e, 0x31, 0xd6, 0x56, 0x30, 0x75, 0xd1, 0x3e, 0x32, 0xdb, 0xbf,
    0x9a, 0xd0, 0x7f, 0x63, 0x50, 0x18, 0x2f, 0x6f, 0x13, 0xbb, 0x98, 0x93,
    0xa1, 0x57, 0xa1, 0xfd, 0xe0, 0xd3, 0x70, 0x9c, 0x40, 0x10, 0x8e, 0x85,
    0x42, 0x44, 0x2d, 0xed, 0x04, 0xc9, 0x0d, 0xe8, 0x6a, 0x39, 0x56, 0x4f,
    0x4b, 0x15, 0xb4, 0xfd, 0xcc, 0xcd, 0x00, 0x5f, 0x64, 0xf3, 0x7e, 0xbd,
    0xf5, 0x56, 0xa9, 0x6a, 0x0b, 0xb1, 0x1b, 0x0f, 0x45, 0x2e, 0xfa, 0xc2,
    0x31, 0x64, 0x26, 0x7c, 0x61, 0x68, 0x6e, 0x19, 0xe2, 0xd0, 0x9e, 0xa9,
    0xf3, 0x84, 0x55, 0xed, 0xd8, 0xbe, 0xbe, 0x90, 0x57, 0x41, 0xd6, 0xb2,
    0x8f, 0x41, 0x2c, 0x93
};

bool rsaVerify(const std::vector<uint8_t>& data, const std::vector<uint8_t>& sig) {
    bool empty = true;
    for (uint8_t b : RSA_MODULUS) if (b) { empty = false; break; }
    if (empty || sig.empty()) return false;

    VMProtectBeginUltra("hope_rsa_verify");
    std::vector<uint8_t> blob(sizeof(BCRYPT_RSAKEY_BLOB) + sizeof(RSA_EXPONENT) + sizeof(RSA_MODULUS));
    BCRYPT_RSAKEY_BLOB hdr{};
    hdr.Magic = BCRYPT_RSAPUBLIC_MAGIC;
    hdr.BitLength = 2048;
    hdr.cbPublicExp = sizeof(RSA_EXPONENT);
    hdr.cbModulus = sizeof(RSA_MODULUS);
    memcpy(blob.data(), &hdr, sizeof(hdr));
    memcpy(blob.data() + sizeof(hdr), RSA_EXPONENT, hdr.cbPublicExp);
    memcpy(blob.data() + sizeof(hdr) + hdr.cbPublicExp, RSA_MODULUS, hdr.cbModulus);

    BCRYPT_ALG_HANDLE alg = nullptr;
    BCRYPT_KEY_HANDLE key = nullptr;
    bool ok = false;
    if (BCryptOpenAlgorithmProvider(&alg, BCRYPT_RSA_ALGORITHM, nullptr, 0) == STATUS_SUCCESS) {
        if (BCryptImportKeyPair(alg, nullptr, BCRYPT_RSAPUBLIC_BLOB, &key, blob.data(), (ULONG)blob.size(), 0) == STATUS_SUCCESS) {
            std::vector<uint8_t> hash = sha256(data.data(), data.size());
            BCRYPT_PKCS1_PADDING_INFO pad{};
            pad.pszAlgId = BCRYPT_SHA256_ALGORITHM;
            NTSTATUS st = BCryptVerifySignature(key, &pad, hash.data(), (ULONG)hash.size(),
                                                const_cast<PUCHAR>(sig.data()), (ULONG)sig.size(), BCRYPT_PAD_PKCS1);
            ok = (st == STATUS_SUCCESS);
            BCryptDestroyKey(key);
        }
        BCryptCloseAlgorithmProvider(alg, 0);
    }
    VMProtectEnd();
    return ok;
}

// ======================================================================= HWID

std::string regValue(HKEY root, const std::string& sub, const std::string& name) {
    char buf[256]{};
    DWORD sz = sizeof(buf);
    if (RegGetValueA(root, sub.c_str(), name.c_str(),
                     RRF_RT_REG_SZ | RRF_SUBKEY_WOW6464KEY, nullptr, buf, &sz) == ERROR_SUCCESS)
        return std::string(buf);
    return {};
}

std::string machineGuid() {
    return regValue(HKEY_LOCAL_MACHINE, XS("SOFTWARE\\Microsoft\\Cryptography"), XS("MachineGuid"));
}

DWORD volumeSerial() {
    DWORD serial = 0;
    std::string root = XS("C:\\");
    GetVolumeInformationA(root.c_str(), nullptr, 0, &serial, nullptr, nullptr, nullptr, 0);
    return serial;
}

std::string computerName() {
    char buf[MAX_COMPUTERNAME_LENGTH + 1]{};
    DWORD sz = sizeof(buf);
    GetComputerNameA(buf, &sz);
    return std::string(buf);
}

std::string cpuSignature() {
    int info[4] = { 0 };
    __cpuid(info, 0);
    char v[13]{};
    memcpy(v + 0, &info[1], 4);
    memcpy(v + 4, &info[3], 4);
    memcpy(v + 8, &info[2], 4);
    __cpuid(info, 1);
    return std::string(v) + "-" + std::to_string(info[0]);
}

// Стабильный отпечаток машины: хэш из нескольких железных признаков.
std::string computeHwid() {
    VMProtectBeginMutation("hope_hwid");
    std::string seed = machineGuid() + "|" + std::to_string(volumeSerial()) + "|"
                     + computerName() + "|" + cpuSignature() + "|" + XS("hope-salt-v2");
    std::string id = toHex(sha256(seed));
    VMProtectEnd();
    return id;
}

// ======================================================================= анти-тампер

// Лёгкая защита самой проверки лицензии от отладки/патча. Не идеал, но поднимает планку:
// если кто-то вскрывает именно разблокировку под отладчиком, выдаём отказ.
bool beingDebugged() {
    if (IsDebuggerPresent()) return true;
    BOOL remote = FALSE;
    CheckRemoteDebuggerPresent(GetCurrentProcess(), &remote);
    if (remote == TRUE) return true;
    // VMProtect (в упакованной сборке): более глубокая проверка отладчика и
    // контроль целостности образа — если файл пропатчен, разблокировку не выдаём.
    if (VMProtectIsDebuggerPresent(true)) return true;
    if (!VMProtectIsValidImageCRC()) return true;
    return false;
}

// Запущен ли инструмент дампа памяти / реверса. Имена сравниваем в нижнем регистре
// по подстроке — ловим x64dbg.exe, ProcessHacker.exe, extremedumper и т.п.
bool dumpToolRunning() {
    static const char* marks[] = {
        "x64dbg", "x32dbg", "ollydbg", "windbg", "ida.exe", "ida64",
        "cheatengine", "processhacker", "procexp", "scylla", "pe-sieve",
        "extremedumper", "megadumper", "universal_fixer", "hxd", "dnspy",
    };
    HANDLE snap = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snap == INVALID_HANDLE_VALUE) return false;
    PROCESSENTRY32W pe{};
    pe.dwSize = sizeof(pe);
    bool found = false;
    if (Process32FirstW(snap, &pe)) {
        do {
            std::string name;
            for (int i = 0; pe.szExeFile[i] && i < 260; ++i) {
                wchar_t c = pe.szExeFile[i];
                if (c >= L'A' && c <= L'Z') c = (wchar_t)(c - L'A' + L'a');
                name.push_back((char)(c & 0xFF));
            }
            for (const char* m : marks) {
                if (name.find(m) != std::string::npos) { found = true; break; }
            }
        } while (!found && Process32NextW(snap, &pe));
    }
    CloseHandle(snap);
    return found;
}

// ======================================================================= сеть

bool httpPost(const std::wstring& host, INTERNET_PORT port, bool https,
              const std::wstring& path, const std::string& body,
              const std::wstring& extraHeaders, std::string& out) {
    bool ok = false;
    HINTERNET ses = WinHttpOpen(L"hopeguard", WINHTTP_ACCESS_TYPE_AUTOMATIC_PROXY,
                                WINHTTP_NO_PROXY_NAME, WINHTTP_NO_PROXY_BYPASS, 0);
    if (!ses) return false;
    HINTERNET con = WinHttpConnect(ses, host.c_str(), port, 0);
    if (con) {
        DWORD flags = https ? WINHTTP_FLAG_SECURE : 0;
        HINTERNET req = WinHttpOpenRequest(con, L"POST", path.c_str(), nullptr,
                                           WINHTTP_NO_REFERER, WINHTTP_DEFAULT_ACCEPT_TYPES, flags);
        if (req) {
            std::wstring headers = L"Content-Type: application/json\r\n" + extraHeaders;
            if (WinHttpSendRequest(req, headers.c_str(), (DWORD)-1L,
                                   (LPVOID)body.data(), (DWORD)body.size(), (DWORD)body.size(), 0)
                && WinHttpReceiveResponse(req, nullptr)) {
                DWORD code = 0, len = sizeof(code);
                WinHttpQueryHeaders(req, WINHTTP_QUERY_STATUS_CODE | WINHTTP_QUERY_FLAG_NUMBER,
                                    WINHTTP_HEADER_NAME_BY_INDEX, &code, &len, WINHTTP_NO_HEADER_INDEX);
                DWORD avail = 0;
                while (WinHttpQueryDataAvailable(req, &avail) && avail > 0) {
                    std::string chunk(avail, '\0');
                    DWORD read = 0;
                    if (!WinHttpReadData(req, chunk.data(), avail, &read)) break;
                    out.append(chunk.data(), read);
                }
                ok = (code == 200);
            }
            WinHttpCloseHandle(req);
        }
        WinHttpCloseHandle(con);
    }
    WinHttpCloseHandle(ses);
    return ok;
}

// ======================================================================= разблокировка

// Разбор ответа сервера и расшифровка блоба.
// Формат ответа: [sig:256][payloadLen:4 LE][payload JSON][ciphertext].
// payload = {"key","hwid","exp","nonce","aes":b64,"iv":b64,"tag":b64}.
bool unlockFromResponse(const std::string& resp, const std::string& hwid,
                        const std::string& nonce, std::vector<uint8_t>& blob) {
    if (resp.size() < 260) return false;
    const uint8_t* p = reinterpret_cast<const uint8_t*>(resp.data());
    std::vector<uint8_t> sig(p, p + 256);
    uint32_t plen = (uint32_t)p[256] | ((uint32_t)p[257] << 8) | ((uint32_t)p[258] << 16) | ((uint32_t)p[259] << 24);
    if (260 + (size_t)plen > resp.size()) return false;

    std::string payload(resp.data() + 260, plen);
    std::vector<uint8_t> payloadBytes(payload.begin(), payload.end());
    std::vector<uint8_t> ct(reinterpret_cast<const uint8_t*>(resp.data()) + 260 + plen,
                            reinterpret_cast<const uint8_t*>(resp.data()) + resp.size());

    // 1) подпись сервера
    if (!rsaVerify(payloadBytes, sig)) return false;

    // 2) привязка к этой машине (защита от переноса ответа на другой ПК)
    std::string respHwid = jsonString(payload, XS("hwid"));
    if (respHwid.empty() || respHwid != hwid) return false;

    // 3) nonce должен совпасть с тем, что мы отправили - иначе это старый/чужой ответ (реплей)
    std::string respNonce = jsonString(payload, XS("nonce"));
    if (respNonce.empty() || respNonce != nonce) return false;

    // 4) срок лицензии ещё не истёк (по локальным часам - базовая проверка)
    std::string expStr = jsonString(payload, XS("exp"));
    if (!expStr.empty()) {
        uint64_t exp = _strtoui64(expStr.c_str(), nullptr, 10);
        if (exp && nowUnixMs() > exp) return false;
    }

    // 5) расшифровка блоба ключом из подписанного payload
    if (ct.empty()) return false; // пустой блоб - не валидный ответ
    std::vector<uint8_t> aes = base64Decode(jsonString(payload, XS("aes")));
    std::vector<uint8_t> iv = base64Decode(jsonString(payload, XS("iv")));
    std::vector<uint8_t> tag = base64Decode(jsonString(payload, XS("tag")));
    return aesGcmDecrypt(aes, iv, tag, ct, blob);
}

#ifdef GUARD_LOCAL
const wchar_t* HOST = L"127.0.0.1";
const INTERNET_PORT PORT = 8080;
const bool HTTPS = false;
#else
const wchar_t* HOST = L"example.up.railway.app"; // TODO: домен сервера на Railway
const INTERNET_PORT PORT = INTERNET_DEFAULT_HTTPS_PORT;
const bool HTTPS = true;
#endif

// Отчёт серверу о нарушении защиты (дамп памяти / отладка / патч). Сервер по
// ключу находит аккаунт-владельца и банит его. Тело подписано тем же HMAC,
// что и запрос разблокировки. Ответ не важен — это fire-and-forget.
void reportSecurity(const std::string& key, const std::string& hwid, const std::string& reason) {
    std::string body = XS("{\"key\":\"") + jsonEscape(key)
                     + XS("\",\"hwid\":\"") + jsonEscape(hwid)
                     + XS("\",\"reason\":\"") + jsonEscape(reason) + XS("\"}");
    std::vector<uint8_t> mac = hmacSha256(sha256(key), body);
    std::wstring hdr = L"X-Sig: ";
    std::string macHex = toHex(mac);
    hdr.append(macHex.begin(), macHex.end());
    hdr += L"\r\n";
    std::string resp;
    httpPost(HOST, PORT, HTTPS, L"/api/security/report", body, hdr, resp);
}

std::vector<uint8_t> doUnlock(const std::string& key, const std::string& hwidIn) {
    std::string hwid = hwidIn.empty() ? computeHwid() : hwidIn;
    // Защита: под отладчиком/при патче образа или при запущенном дампере —
    // сообщаем серверу (аккаунт банится) и разблокировку не выдаём.
    if (beingDebugged())   { reportSecurity(key, hwid, XS("debugger"));    return {}; }
    if (dumpToolRunning()) { reportSecurity(key, hwid, XS("memory-dump")); return {}; }

    // свежий nonce на каждый запрос - сервер вернёт его в подписанном ответе (анти-реплей)
    std::string nonce = randomHex(16);

    // тело с экранированием значений (на случай спецсимволов в ключе)
    std::string body = XS("{\"key\":\"") + jsonEscape(key)
                     + XS("\",\"hwid\":\"") + jsonEscape(hwid)
                     + XS("\",\"nonce\":\"") + jsonEscape(nonce) + XS("\"}");

    // HMAC сырого тела на ключе sha256(key) - сервер проверяет целостность запроса
    std::vector<uint8_t> mac = hmacSha256(sha256(key), body);
    std::wstring hdr = L"X-Sig: ";
    std::string macHex = toHex(mac);
    hdr.append(macHex.begin(), macHex.end());
    hdr += L"\r\n";

    std::string resp;
    if (!httpPost(HOST, PORT, HTTPS, L"/api/license/native", body, hdr, resp) || resp.empty())
        return {};

    std::vector<uint8_t> blob;
    if (!unlockFromResponse(resp, hwid, nonce, blob)) return {};
    return blob;
}

} // namespace

// ======================================================================= JNI

extern "C" {

JNIEXPORT jstring JNICALL Java_dev_hope_guard_Guard_ping(JNIEnv* env, jclass) {
    return env->NewStringUTF(ver().c_str());
}

JNIEXPORT jstring JNICALL Java_dev_hope_guard_Guard_hwid(JNIEnv* env, jclass) {
    return env->NewStringUTF(computeHwid().c_str());
}

// Возвращает расшифрованный блоб разблокировки или пустой массив при отказе.
JNIEXPORT jbyteArray JNICALL Java_dev_hope_guard_Guard_unlock(JNIEnv* env, jclass, jstring jkey, jstring jhwid) {
    std::vector<uint8_t> blob = doUnlock(jstr(env, jkey), jstr(env, jhwid));
    jbyteArray arr = env->NewByteArray((jsize)blob.size());
    if (!blob.empty())
        env->SetByteArrayRegion(arr, 0, (jsize)blob.size(), reinterpret_cast<const jbyte*>(blob.data()));
    return arr;
}

} // extern "C"
