Unicode true
!define APP "Hit Launcher"
!define VER "2.88.0"
Name "${APP}"
OutFile "..\dist\MogLauncher-Setup.exe"
InstallDir "$LOCALAPPDATA\Programs\MogLauncher"
InstallDirRegKey HKCU "Software\MogLauncher" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID zlib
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

VIProductVersion "${VER}.0"
VIAddVersionKey /LANG=${LANG_RUSSIAN} "ProductName" "MogLauncher"
VIAddVersionKey /LANG=${LANG_RUSSIAN} "FileDescription" "Установщик Hit Launcher"
VIAddVersionKey /LANG=${LANG_RUSSIAN} "FileVersion" "${VER}"
VIAddVersionKey /LANG=${LANG_RUSSIAN} "LegalCopyright" "MogLauncher"

!macro CheckClosed
  StrCpy $1 0
  IfFileExists "$INSTDIR\MogLauncher.exe" 0 done
  retry:
  ClearErrors
  FileOpen $0 "$INSTDIR\MogLauncher.exe" a
  IfErrors locked
  FileClose $0
  Goto done
  locked:
  IfSilent wait_for_exit manual_retry
  wait_for_exit:
    IntOp $1 $1 + 1
    IntCmp $1 40 timeout retry_pause timeout
  retry_pause:
    Sleep 500
    Goto retry
  timeout:
    MessageBox MB_OK|MB_ICONEXCLAMATION "Hit Launcher ещё открыт или папка недоступна. Закрой игру и лаунчер, затем повтори установку."
    SetErrorLevel 1
    Abort
  manual_retry:
  MessageBox MB_RETRYCANCEL|MB_ICONEXCLAMATION "Закрой Hit Launcher и повтори попытку. Проверь доступ к папке установки." /SD IDCANCEL IDRETRY retry
  Abort
  done:
!macroend

Section "MogLauncher"
  IfSilent 0 +2
    Sleep 1600
  !insertmacro CheckClosed
  SetOutPath "$INSTDIR"
  File /r "..\dist\win-unpacked\*.*"
  File "icon.ico"
  SetShellVarContext current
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
  !insertmacro CheckClosed
  Delete "$DESKTOP\MogLauncher.lnk"
  Delete "$DESKTOP\Hit Launcher.lnk"
  RMDir /r "$SMPROGRAMS\MogLauncher"
  Delete "$INSTDIR\LICENSE.electron.txt"
  Delete "$INSTDIR\LICENSES.chromium.html"
  Delete "$INSTDIR\MogLauncher.exe"
  Delete "$INSTDIR\chrome_100_percent.pak"
  Delete "$INSTDIR\chrome_200_percent.pak"
  Delete "$INSTDIR\d3dcompiler_47.dll"
  Delete "$INSTDIR\ffmpeg.dll"
  Delete "$INSTDIR\icudtl.dat"
  Delete "$INSTDIR\libEGL.dll"
  Delete "$INSTDIR\libGLESv2.dll"
  Delete "$INSTDIR\locales\af.pak"
  Delete "$INSTDIR\locales\am.pak"
  Delete "$INSTDIR\locales\ar.pak"
  Delete "$INSTDIR\locales\bg.pak"
  Delete "$INSTDIR\locales\bn.pak"
  Delete "$INSTDIR\locales\ca.pak"
  Delete "$INSTDIR\locales\cs.pak"
  Delete "$INSTDIR\locales\da.pak"
  Delete "$INSTDIR\locales\de.pak"
  Delete "$INSTDIR\locales\el.pak"
  Delete "$INSTDIR\locales\en-GB.pak"
  Delete "$INSTDIR\locales\en-US.pak"
  Delete "$INSTDIR\locales\es-419.pak"
  Delete "$INSTDIR\locales\es.pak"
  Delete "$INSTDIR\locales\et.pak"
  Delete "$INSTDIR\locales\fa.pak"
  Delete "$INSTDIR\locales\fi.pak"
  Delete "$INSTDIR\locales\fil.pak"
  Delete "$INSTDIR\locales\fr.pak"
  Delete "$INSTDIR\locales\gu.pak"
  Delete "$INSTDIR\locales\he.pak"
  Delete "$INSTDIR\locales\hi.pak"
  Delete "$INSTDIR\locales\hr.pak"
  Delete "$INSTDIR\locales\hu.pak"
  Delete "$INSTDIR\locales\id.pak"
  Delete "$INSTDIR\locales\it.pak"
  Delete "$INSTDIR\locales\ja.pak"
  Delete "$INSTDIR\locales\kn.pak"
  Delete "$INSTDIR\locales\ko.pak"
  Delete "$INSTDIR\locales\lt.pak"
  Delete "$INSTDIR\locales\lv.pak"
  Delete "$INSTDIR\locales\ml.pak"
  Delete "$INSTDIR\locales\mr.pak"
  Delete "$INSTDIR\locales\ms.pak"
  Delete "$INSTDIR\locales\nb.pak"
  Delete "$INSTDIR\locales\nl.pak"
  Delete "$INSTDIR\locales\pl.pak"
  Delete "$INSTDIR\locales\pt-BR.pak"
  Delete "$INSTDIR\locales\pt-PT.pak"
  Delete "$INSTDIR\locales\ro.pak"
  Delete "$INSTDIR\locales\ru.pak"
  Delete "$INSTDIR\locales\sk.pak"
  Delete "$INSTDIR\locales\sl.pak"
  Delete "$INSTDIR\locales\sr.pak"
  Delete "$INSTDIR\locales\sv.pak"
  Delete "$INSTDIR\locales\sw.pak"
  Delete "$INSTDIR\locales\ta.pak"
  Delete "$INSTDIR\locales\te.pak"
  Delete "$INSTDIR\locales\th.pak"
  Delete "$INSTDIR\locales\tr.pak"
  Delete "$INSTDIR\locales\uk.pak"
  Delete "$INSTDIR\locales\ur.pak"
  Delete "$INSTDIR\locales\vi.pak"
  Delete "$INSTDIR\locales\zh-CN.pak"
  Delete "$INSTDIR\locales\zh-TW.pak"
  Delete "$INSTDIR\resources.pak"
  Delete "$INSTDIR\snapshot_blob.bin"
  Delete "$INSTDIR\v8_context_snapshot.bin"
  Delete "$INSTDIR\vk_swiftshader.dll"
  Delete "$INSTDIR\vk_swiftshader_icd.json"
  Delete "$INSTDIR\vulkan-1.dll"
  Delete "$INSTDIR\resources\app.asar"
  RMDir /r "$INSTDIR\resources\runtime\java-21"
  RMDir /r "$INSTDIR\resources\runtime\java-25"
  RMDir "$INSTDIR\resources\runtime"
  Delete "$INSTDIR\Лицензии\ASM.txt"
  Delete "$INSTDIR\Лицензии\Источники.txt"
  Delete "$INSTDIR\Лицензии\Apache-2.0.txt"
  Delete "$INSTDIR\Лицензии\Fabric-Loader.txt"
  Delete "$INSTDIR\Лицензии\Mixin.txt"
  Delete "$INSTDIR\Лицензии\Fabric.json"
  RMDir "$INSTDIR\Лицензии"
  Delete "$INSTDIR\icon.ico"
  Delete "$INSTDIR\Удалить MogLauncher.exe"
  RMDir "$INSTDIR\locales"
  RMDir "$INSTDIR\resources"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MogLauncher"
SectionEnd
