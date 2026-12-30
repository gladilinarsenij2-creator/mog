Unicode true
!include "MUI2.nsh"
!include "StrFunc.nsh"
!include "LogicLib.nsh"
!include "x64.nsh"
${StrStr}
!include "Payload.nsh"
Name "Hit Launcher 2.86.0"
OutFile "MogLauncher-Setup.exe"
RequestExecutionLevel user
InstallDir "$LOCALAPPDATA\Programs\MogLauncher"
InstallDirRegKey HKCU "Software\MogLauncher" "InstallDir"
Icon "../source/launcher/build/icon.ico"
ShowInstDetails show
VIProductVersion "2.86.0.0"
VIAddVersionKey "ProductName" "Hit Launcher"
VIAddVersionKey "FileDescription" "Обновление Hit Launcher"
VIAddVersionKey "FileVersion" "2.86.0"
VIAddVersionKey "LegalCopyright" "Hit Launcher"
Var AppFile
Var BinPath
Var Problem
Var Part
Var Pieces
Var StartFolder
!define MUI_DIRECTORYPAGE_TEXT_TOP "Выбери папку установленного Hit Launcher. Профили, миры и ключ доступа останутся на месте."
!define MUI_PAGE_CUSTOMFUNCTION_PRE DirectoryPage
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_LANGUAGE "Russian"

Function DirectoryPage
  StrCmp $9 "1" 0 +2
    Abort
FunctionEnd

Function .onInit
  StrCpy $BinPath "$SYSDIR"
  ${If} ${RunningX64}
    StrCpy $BinPath "$WINDIR\Sysnative"
  ${EndIf}
  StrCpy $9 ""
  GetFullPathName $StartFolder "."
  IfFileExists "$INSTDIR\resources\app.asar" done
  IfFileExists "$StartFolder\resources\app.asar" 0 ask
  StrCpy $INSTDIR "$StartFolder"
  Goto done
  ask:
  SetSilent normal
  done:
  IfSilent 0 +3
    SetSilent normal
    Goto silent
  Return
  silent:
    SetAutoClose true
    StrCpy $9 "1"
FunctionEnd

Function FailUpdate
  SetSilent normal
  MessageBox MB_OK|MB_ICONEXCLAMATION "$Problem"
  SetErrorLevel 1
  Quit
FunctionEnd

Section "Hit Launcher"
  InitPluginsDir
  StrCpy $AppFile "MogLauncher.exe"
  IfFileExists "$INSTDIR\MogLauncher.exe" found
  StrCpy $AppFile "Hit Launcher.exe"
  IfFileExists "$INSTDIR\Hit Launcher.exe" found
  Goto missing
  found:
  IfFileExists "$INSTDIR\resources\app.asar" start
  missing:
  StrCpy $Problem "Выбери папку Hit Launcher с приложением и папкой resources. Для первой установки используй полный ZIP."
  Call FailUpdate
  start:
  StrCmp $9 "1" 0 +2
    Sleep 1850
  SetSilent normal
  SetOutPath "$PLUGINSDIR"
  StrCpy $Problem "Для обновления нужны Windows 10 версии 1803 или новее и штатные программы curl, certutil и tar. Можно использовать полный ZIP."
  IfFileExists "$BinPath\curl.exe" +2
    Call FailUpdate
  IfFileExists "$BinPath\tar.exe" +2
    Call FailUpdate
  IfFileExists "$BinPath\certutil.exe" +2
    Call FailUpdate
  StrCpy $Problem "Закрой Hit Launcher и повтори установку. Не удалось получить доступ к файлам."
  ClearErrors
  FileOpen $0 "$INSTDIR\$AppFile" a
  IfErrors 0 +2
    Call FailUpdate
  FileClose $0
  StrCpy $Part 0
  StrCpy $Pieces ""
  loop:
    IntFmt $1 "%02d" $Part
    IntOp $Part $Part + 1
    DetailPrint "Получение обновления из GitHub · $Part / ${PARTS}"
    nsExec::ExecToStack /TIMEOUT=150000 '"$BinPath\curl.exe" -q --fail --silent --show-error --location --proto "=https" --retry 2 --max-time 45 -o "part$1" "${ORIGIN}/files.$1"'
    Pop $2
    Pop $3
    ${If} $2 != 0
      StrCpy $Problem "Не удалось получить часть $Part обновления. Проверь доступ к GitHub. Файлы лаунчера не изменены."
      Call FailUpdate
    ${EndIf}
    StrCpy $Pieces "$Pieces+part$1"
    IntCmp $Part ${PARTS} join loop join
  join:
    DetailPrint "Проверка SHA-256"
    StrCpy $Pieces $Pieces "" 1
    nsExec::ExecToStack '"$BinPath\cmd.exe" /d /c copy /b $Pieces version.zip'
    Pop $2
    Pop $3
    StrCpy $Problem "Не удалось проверить целостность пакета. Исходная версия сохранена."
    StrCmp $2 "0" +2
      Call FailUpdate
    nsExec::ExecToStack '"$BinPath\certutil.exe" -hashfile version.zip SHA256'
    Pop $2
    Pop $3
    StrCmp $2 "0" +2
      Call FailUpdate
    ${StrStr} $4 "$3" "${CHECKSUM}"
    StrCmp $4 "" 0 +2
      Call FailUpdate
    nsExec::ExecToStack '"$BinPath\tar.exe" -xf version.zip resources/app.asar'
    Pop $2
    Pop $3
    StrCmp $2 "0" +2
      Call FailUpdate
    IfFileExists "$PLUGINSDIR\resources\app.asar" +2
      Call FailUpdate
    StrCpy $Problem "Не удалось заменить файл приложения. Закрой лаунчер и проверь свободное место."
    ClearErrors
    GetTempFileName $5 "$INSTDIR\resources"
    GetTempFileName $6 "$INSTDIR\resources"
    IfErrors 0 +2
      Call FailUpdate
    StrCpy $8 "$PLUGINSDIR\resources\app.asar"
    System::Call 'kernel32::CopyFileW(w r8,w r5,i 0)i.r0'
    Delete "$6"
    StrCmp $0 1 +2
      Call FailUpdate
    nsExec::ExecToStack '"$BinPath\certutil.exe" -hashfile "$5" SHA256'
    Pop $2
    Pop $3
    StrCmp $2 "0" +2
      Call FailUpdate
    ${StrStr} $4 "$3" "${ASAR_HASH}"
    StrCmp $4 "" 0 +2
      Call FailUpdate
    DetailPrint "Установка обновления Hit Launcher"
    StrCpy $7 "$INSTDIR\resources\app.asar"
    System::Call 'kernel32::ReplaceFileW(w r7,w r5,w r6,i 0,p 0,p 0)i.r0'
    ${If} $0 = 0
      IfFileExists "$7" +2
        Rename "$6" "$7"
      Delete "$5"
      Call FailUpdate
    ${EndIf}
    Delete "$6"
    ReadRegStr $0 HKCU "Software\MogLauncher" "InstallDir"
    ${If} $0 == $INSTDIR
      WriteRegStr HKCU "Software\Microsoft\Windows\CurrentVersion\Uninstall\MogLauncher" "DisplayVersion" "2.86.0"
    ${EndIf}
    SetOutPath "$INSTDIR"
    Exec '"$INSTDIR\$AppFile"'
SectionEnd
