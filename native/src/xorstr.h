#pragma once
#include <string>
#include <cstddef>

// Шифрование строк на этапе компиляции: в бинарнике лежит XOR-мусор,
// в открытом виде строка собирается только в рантайме. Нужно, чтобы в DLL
// не светились адрес сервера, имена и прочее при простом просмотре строк.
//
// Использование: std::string url = XS("https://example/api");

namespace guard {

template <std::size_t N>
struct XorStr {
    char data[N]{};
    // ключ зависит от длины — у каждой строки свой поток
    constexpr explicit XorStr(const char (&s)[N]) {
        for (std::size_t i = 0; i < N; ++i)
            data[i] = static_cast<char>(s[i] ^ static_cast<char>(0x5A + (i * 7) + (N * 3)));
    }
    std::string decrypt() const {
        std::string out;
        out.resize(N - 1);
        for (std::size_t i = 0; i < N - 1; ++i)
            out[i] = static_cast<char>(data[i] ^ static_cast<char>(0x5A + (i * 7) + (N * 3)));
        return out;
    }
};

} // namespace guard

// лямбда делает XorStr constexpr-объектом (ключ зашит в код), decrypt — в рантайме
#define XS(s) ([] { constexpr guard::XorStr<sizeof(s)> _xs(s); return _xs; }().decrypt())
