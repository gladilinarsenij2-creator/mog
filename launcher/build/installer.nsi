Unicode true
!define APP "Hit Launcher"
!define VER "2.80.1"
Name "${APP}"
OutFile "..\dist\MogLauncher-Setup.exe"
InstallDir "$LOCALAPPDATA\Programs\MogLauncher"
InstallDirRegKey HKCU "Software\MogLauncher" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma
!include "MUI2.nsh"
!define MUI_ICON "icon.ico"
!define MUI_UNICON "icon.ico"
!define MUI_ABORTWARNING
!define MUI_FINISHPAGE_RUN "$INSTDIR\MogLauncher.exe"
!define MUI_FINISHPAGE_RUN_TEXT "Запустить Hit Launcher"
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "Russian"

VIProductVersion "2.80.1.0"
VIAddVersionKey /LANG=${LANG_RUSSIAN} "ProductName" "MogLauncher"
VIAddVersionKey /LANG=${LANG_RUSSIAN} "FileDescription" "Установщик MogLauncher"
VIAddVersionKey /LANG=${LANG_RUSSIAN} "FileVersion" "${VER}"
VIAddVersionKey /LANG=${LANG_RUSSIAN} "LegalCopyright" "MogLauncher"

Section "MogLauncher"
  ; закрыть запущенный лаунчер перед обновлением
  nsExec::Exec 'taskkill /IM MogLauncher.exe /F'
  Sleep 800
  SetOutPath "$INSTDIR"
  File /r "..\dist\win-unpacked\*.*"
  File "icon.ico"
  WriteRegStr HKCU "Software\MogLauncher" "InstallDir" "$INSTDIR"
  WriteUninstaller "$INSTDIR\Удалить MogLauncher.exe"
  Delete "$DESKTOP\MogLauncher.lnk"
  Delete "$SMPROGRAMS\MogLauncher\MogLauncher.lnk"
  CreateShortcut "$DESKTOP\Hit Launcher.lnk" "$INSTDIR\MogLauncher.exe" "" "$INSTDIR\icon.ico"
  CreateDirectory "$SMPROGRAMS\MogLauncher"
  CreateShortcut "$SMPROGRAMS\MogLauncher\Hit Launcher.lnk" "$INSTDIR\MogLauncher.exe" "" "$INSTDIR\icon.ico"
  CreateShortcut "$SMPROGRAMS\MogLauncher\Удалить MogLauncher.lnk" "$INSTDIR\Удалить MogLauncher.exe"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MogLauncher" "DisplayName" "Hit Launcher"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MogLauncher" "DisplayVersion" "${VER}"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MogLauncher" "Publisher" "MogLauncher"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MogLauncher" "DisplayIcon" "$INSTDIR\icon.ico"
  WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MogLauncher" "UninstallString" '"$INSTDIR\Удалить MogLauncher.exe"'
SectionEnd

; автообновление: лаунчер ставит обнову тихо (/S) — после установки запускаем его снова
Function .onInstSuccess
  IfSilent 0 +2
    Exec '"$INSTDIR\MogLauncher.exe"'
FunctionEnd

Section "Uninstall"
  nsExec::Exec 'taskkill /IM MogLauncher.exe /F'
  Delete "$DESKTOP\MogLauncher.lnk"
  Delete "$DESKTOP\Hit Launcher.lnk"
  RMDir /r "$SMPROGRAMS\MogLauncher"
  RMDir /r "$INSTDIR"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MogLauncher"
SectionEnd
