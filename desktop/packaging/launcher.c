// Nazzemli.exe: starts the bundled Java runtime with the app, without a console window.


#include <windows.h>
#include <shlwapi.h>
#include <stdio.h>

int WINAPI wWinMain(HINSTANCE h, HINSTANCE p, LPWSTR args, int show) {
    wchar_t exe[MAX_PATH], dir[MAX_PATH], cmd[8192];
    GetModuleFileNameW(NULL, exe, MAX_PATH);
    wcscpy(dir, exe); PathRemoveFileSpecW(dir);
    _snwprintf(cmd, 8192,
        L"\"%s\\runtime\\bin\\javaw.exe\" -Xss2m -Xmx768m -XX:+UseSerialGC -Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8"
        L" -Dnazzemli.exe=\"%s\" -cp \"%s\\app\\lib\\*\" com.nazzemli.desktop.MainKt %s",
        dir, exe, dir, args ? args : L"");
    STARTUPINFOW si; PROCESS_INFORMATION pi;
    ZeroMemory(&si, sizeof si); si.cb = sizeof si; ZeroMemory(&pi, sizeof pi);
    if (!CreateProcessW(NULL, cmd, NULL, NULL, FALSE, 0, NULL, dir, &si, &pi)) {
        MessageBoxW(NULL, L"\u062a\u0639\u0630\u0651\u0631 \u062a\u0634\u063a\u064a\u0644 \u0646\u0638\u0651\u0645\u0644\u064a. \u0623\u0639\u062f \u062a\u062b\u0628\u064a\u062a \u0627\u0644\u062a\u0637\u0628\u064a\u0642.", L"Nazzemli", MB_ICONERROR);
        return 1;
    }
    CloseHandle(pi.hThread); CloseHandle(pi.hProcess);
    return 0;
}
