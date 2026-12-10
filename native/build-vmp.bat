@echo off
setlocal
REM --- Protected build of hopeguard.dll (VMProtect) ---
REM 1) compile raw DLL with VMProtect SDK markers (/DGUARD_VMP) + .map symbols
REM 2) pack it with VMProtect.exe using hopeguard.vmp -> build\hopeguard.dll

call "C:\Program Files\Microsoft Visual Studio\18\Community\VC\Auxiliary\Build\vcvars64.bat" >nul
if errorlevel 1 (echo VCVARS_FAILED & exit /b 1)

if not exist build mkdir build
set "JH=C:\Users\PC\.jdks\temurin-21"
set "VMPROOT=C:\Users\PC\Desktop\HopeLoader\VMProtect 3.9.6"

echo [vmp] compiling raw dll with markers...
cl /nologo /LD /O2 /std:c++20 /EHsc /DGUARD_VMP /I "%JH%\include" /I "%JH%\include\win32" /I third_party\vmprotect src\guard.cpp /Fe:build\hopeguard.raw.dll /Fo:build\ /link /LIBPATH:third_party\vmprotect /MAP:build\hopeguard.map
if errorlevel 1 (echo COMPILE_FAILED & exit /b 1)

if not exist "%VMPROOT%\VMProtect.exe" (
  echo VMPROTECT_NOT_FOUND: "%VMPROOT%\VMProtect.exe"
  echo Raw dll is at build\hopeguard.raw.dll - open hopeguard.vmp in VMProtect GUI to pack it.
  exit /b 2
)

echo [vmp] packing with VMProtect...
"%VMPROOT%\VMProtect.exe" "%~dp0hopeguard.vmp"
if errorlevel 1 (echo VMPROTECT_FAILED & exit /b 1)

echo VMP_OK: build\hopeguard.dll
echo Reminder: update EXPECTED_SHA256 in Guard.java with the hash of the packed dll:
echo   certutil -hashfile build\hopeguard.dll SHA256
exit /b 0
