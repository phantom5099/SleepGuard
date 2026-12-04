@echo off
chcp 65001 >nul
set ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk
set ANDROID_SDK_ROOT=%LOCALAPPDATA%\Android\Sdk
echo 正在启动虚拟手机 SleepGuard_API35（请勿关闭虚拟手机窗口）...
start "" "%ANDROID_HOME%\emulator\emulator.exe" -avd SleepGuard_API35
