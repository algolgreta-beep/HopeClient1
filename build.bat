@echo off
setlocal
call "C:\Program Files\Microsoft Visual Studio\18\Community\VC\Auxiliary\Build\vcvarsall.bat" x64 >nul || exit /b 1
cd /d "%~dp0"
if not exist build mkdir build
cl /nologo /std:c++20 /O2 /MT /EHsc /DUNICODE /D_UNICODE /W3 /D_CRT_SECURE_NO_WARNINGS src\hwid_spoof.cpp /LD /Fe:build\hwid_spoof.dll /Fo:build\ /link /SUBSYSTEM:WINDOWS || exit /b 1
cl /nologo /std:c++20 /O2 /MT /EHsc /DUNICODE /D_UNICODE /W3 /D_CRT_SECURE_NO_WARNINGS src\hwid_injector.cpp /Fe:build\hwid_inject.exe /Fo:build\ || exit /b 1
echo BUILD OK