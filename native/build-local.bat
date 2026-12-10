@echo off
setlocal
call "C:\Program Files\Microsoft Visual Studio\18\Community\VC\Auxiliary\Build\vcvars64.bat" >nul
if not exist build mkdir build
set JH=C:\Users\PC\.jdks\temurin-21
cl /nologo /LD /O2 /std:c++20 /EHsc /DGUARD_LOCAL /I "%JH%\include" /I "%JH%\include\win32" src\guard.cpp /Fe:build\hopeguard-local.dll /Fo:build\local_ /link bcrypt.lib winhttp.lib advapi32.lib
if %errorlevel% neq 0 (echo BUILD_FAILED & exit /b 1)
echo BUILD_OK
