; Nazzemli for Windows: per-user installer (no admin needed)
Unicode true
!include "MUI2.nsh"
!define APP "Nazzemli"
!define APPAR "نظّملي"
!ifndef VERSION
  !define VERSION "1.0.0"
!endif
Name "${APPAR}"
OutFile "${OUTDIR}\Nazzemli-Setup-${VERSION}.exe"
InstallDir "$LOCALAPPDATA\Programs\${APP}"
RequestExecutionLevel user
SetCompressor /SOLID lzma
BrandingText "${APPAR} ${VERSION}"
VIProductVersion "${VERSION}.0"
VIAddVersionKey /LANG=1033 "ProductName" "${APP}"
VIAddVersionKey /LANG=1033 "FileDescription" "${APP} Setup"
VIAddVersionKey /LANG=1033 "FileVersion" "${VERSION}"
VIAddVersionKey /LANG=1033 "LegalCopyright" "${APP}"

!define MUI_ICON "nazzemli.ico"
!define MUI_UNICON "nazzemli.ico"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\Nazzemli.exe"
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "Arabic"
!insertmacro MUI_LANGUAGE "English"

!macro StopApp
  ; 1) ask the running app to quit (it listens on 127.0.0.1:47230), 2) kill any javaw from this install, 3) wait until files are free
  nsExec::Exec `powershell -NoProfile -WindowStyle Hidden -Command "try { $$c = New-Object Net.Sockets.TcpClient('127.0.0.1', 47230); $$w = New-Object IO.StreamWriter($$c.GetStream()); $$w.WriteLine('quit'); $$w.Flush(); $$c.Close() } catch {}; Start-Sleep -Milliseconds 1500; Get-CimInstance Win32_Process -Filter \"Name='javaw.exe' OR Name='java.exe'\" | Where-Object { $$_.ExecutablePath -like '*\Nazzemli\runtime\*' -or $$_.CommandLine -like '*com.nazzemli.desktop.MainKt*' } | ForEach-Object { Invoke-CimMethod -InputObject $$_ -MethodName Terminate | Out-Null }; $$f = '$INSTDIR\runtime\bin\awt.dll'; for ($$i = 0; $$i -lt 20 -and (Test-Path $$f); $$i++) { try { [IO.File]::Open($$f, 'Open', 'ReadWrite', 'None').Close(); break } catch { Start-Sleep -Milliseconds 500 } }"`
!macroend

Section "Install"
  !insertmacro StopApp
  SetOutPath "$INSTDIR"
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  File "${STAGE}\Nazzemli.exe"
  File /r "${STAGE}\app"
  File /r "${STAGE}\runtime"
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  CreateShortCut "$SMPROGRAMS\${APPAR}.lnk" "$INSTDIR\Nazzemli.exe"
  CreateShortCut "$DESKTOP\${APPAR}.lnk" "$INSTDIR\Nazzemli.exe"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "Nazzemli" '"$INSTDIR\Nazzemli.exe" --background'
  !define UK "Software\Microsoft\Windows\CurrentVersion\Uninstall\${APP}"
  WriteRegStr HKCU "${UK}" "DisplayName" "${APPAR} (Nazzemli)"
  WriteRegStr HKCU "${UK}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${UK}" "Publisher" "${APP}"
  WriteRegStr HKCU "${UK}" "DisplayIcon" "$INSTDIR\Nazzemli.exe"
  WriteRegStr HKCU "${UK}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${UK}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegDWORD HKCU "${UK}" "NoModify" 1
  WriteRegDWORD HKCU "${UK}" "NoRepair" 1
SectionEnd

Section "Uninstall"
  !insertmacro StopApp
  Delete "$SMPROGRAMS\${APPAR}.lnk"
  Delete "$DESKTOP\${APPAR}.lnk"
  DeleteRegValue HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "Nazzemli"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\${APP}"
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  Delete "$INSTDIR\Nazzemli.exe"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
  ; Tasks and images in %APPDATA%\Nazzemli are kept on purpose.
SectionEnd
