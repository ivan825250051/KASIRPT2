#define MyAppName "Rock Pizza"
#define MyAppVersion "1.0.7"
#define MyAppPublisher "Ivan et all"
#define MyAppExeName "RockPizza.exe"
#define DoubleAmp(Value) StringChange(Value, "&", "&&")
#define EscapeConstArgument(Value) StringChange(StringChange(StringChange(Value, "%", "%25"), ",", "%2c"), "}", "%7d")

; Otomatis mengikuti lokasi folder tempat rockpizzasetup.iss berada (GUIAPP)
#define MyProjectPath RemoveBackslashUnlessRoot(SourcePath)
#define MyProjectDir AddBackslash(MyProjectPath)

; Variabel bantu auto-deteksi path JavaFX & JDK di laptop mana pun
#define FindHandle 0
#define FindResult 0
#define FoundPath ""
#define ScanBase ""
#define ScanCheckFile ""
#define CandidateName ""
#define EnvCandidate ""

#sub CheckFoundDir
  #if FoundPath == ""
    #expr CandidateName = FindGetFileName(FindHandle)
    #if (CandidateName != ".") && (CandidateName != "..")
      #if FileExists(AddBackslash(ScanBase) + CandidateName + "\" + ScanCheckFile)
        #expr FoundPath = AddBackslash(ScanBase) + CandidateName
      #endif
    #endif
  #endif
#endsub

; ==================== AUTO-DETEKSI JAVAFX SDK ====================
#expr FoundPath = ""
#expr ScanCheckFile = "lib\javafx.controls.jar"

; 1. Cek folder javafx lokal di dalam GUIAPP (jika ikut disertakan di ZIP)
#if (FoundPath == "") && FileExists(MyProjectDir + "javafx\lib\javafx.controls.jar")
  #expr FoundPath = MyProjectDir + "javafx"
#endif

; 2. Cek environment variable khusus ROCKPIZZA_JAVAFX_PATH
#if FoundPath == ""
  #expr EnvCandidate = GetEnv("ROCKPIZZA_JAVAFX_PATH")
  #if EnvCandidate != ""
    #expr EnvCandidate = RemoveBackslashUnlessRoot(EnvCandidate)
    #if FileExists(EnvCandidate + "\lib\javafx.controls.jar")
      #expr FoundPath = EnvCandidate
    #elif FileExists(EnvCandidate + "\javafx.controls.jar")
      #expr FoundPath = ExtractFileDir(EnvCandidate)
    #endif
  #endif
#endif

; 3. Cek path default di laptop pengembangan
#if (FoundPath == "") && FileExists("C:\javafx-sdk-27.0.1\lib\javafx.controls.jar")
  #expr FoundPath = "C:\javafx-sdk-27.0.1"
#endif

; 4. Cek environment variable standar JAVAFX_HOME dan PATH_TO_FX
#if FoundPath == ""
  #expr EnvCandidate = GetEnv("JAVAFX_HOME")
  #if EnvCandidate != ""
    #expr EnvCandidate = RemoveBackslashUnlessRoot(EnvCandidate)
    #if FileExists(EnvCandidate + "\lib\javafx.controls.jar")
      #expr FoundPath = EnvCandidate
    #elif FileExists(EnvCandidate + "\javafx.controls.jar")
      #expr FoundPath = ExtractFileDir(EnvCandidate)
    #endif
  #endif
#endif

#if FoundPath == ""
  #expr EnvCandidate = GetEnv("PATH_TO_FX")
  #if EnvCandidate != ""
    #expr EnvCandidate = RemoveBackslashUnlessRoot(EnvCandidate)
    #if FileExists(EnvCandidate + "\lib\javafx.controls.jar")
      #expr FoundPath = EnvCandidate
    #elif FileExists(EnvCandidate + "\javafx.controls.jar")
      #expr FoundPath = ExtractFileDir(EnvCandidate)
    #endif
  #endif
#endif

; 5. Auto-scan lokasi instalasi JavaFX yang umum di Windows
#if (FoundPath == "") && DirExists("C:\")
  #expr ScanBase = "C:\"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "javafx-sdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#if (FoundPath == "") && DirExists("C:\javafx-sdk")
  #expr ScanBase = "C:\javafx-sdk"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "javafx-sdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#if (FoundPath == "") && DirExists("C:\Program Files\Java")
  #expr ScanBase = "C:\Program Files\Java"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "javafx-sdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#if (FoundPath == "") && DirExists("C:\Program Files")
  #expr ScanBase = "C:\Program Files"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "javafx-sdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#expr EnvCandidate = GetEnv("USERPROFILE")
#if (FoundPath == "") && (EnvCandidate != "") && DirExists(EnvCandidate)
  #expr ScanBase = EnvCandidate
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "javafx-sdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#if (FoundPath == "") && (EnvCandidate != "") && DirExists(AddBackslash(EnvCandidate) + "Downloads")
  #expr ScanBase = AddBackslash(EnvCandidate) + "Downloads"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "javafx-sdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#define MyJavaFxPath (FoundPath != "" ? RemoveBackslashUnlessRoot(FoundPath) : "")
#if MyJavaFxPath == ""
  #error "JavaFX SDK tidak ditemukan! Install JavaFX SDK di C:\javafx-sdk-..., salin ke folder GUIAPP\javafx, atau set environment variable JAVAFX_HOME / PATH_TO_FX."
#endif

; ==================== AUTO-DETEKSI JDK ====================
#expr FoundPath = ""
#expr ScanCheckFile = "bin\javaw.exe"

; 1. Cek folder jdk lokal di dalam GUIAPP (jika ikut disertakan di ZIP)
#if (FoundPath == "") && FileExists(MyProjectDir + "jdk\bin\javaw.exe")
  #expr FoundPath = MyProjectDir + "jdk"
#endif

; 2. Cek environment variable khusus ROCKPIZZA_JDK_PATH
#if FoundPath == ""
  #expr EnvCandidate = GetEnv("ROCKPIZZA_JDK_PATH")
  #if EnvCandidate != ""
    #expr EnvCandidate = RemoveBackslashUnlessRoot(EnvCandidate)
    #if FileExists(EnvCandidate + "\bin\javaw.exe")
      #expr FoundPath = EnvCandidate
    #endif
  #endif
#endif

; 3. Cek path default di laptop pengembangan (prioritas JDK 27 sesuai bytecode JAR)
#if (FoundPath == "") && FileExists("C:\Program Files\Java\jdk-27.0.1.0.3\bin\javaw.exe")
  #expr FoundPath = "C:\Program Files\Java\jdk-27.0.1.0.3"
#endif

#if (FoundPath == "") && DirExists("C:\Program Files\Java")
  #expr ScanBase = "C:\Program Files\Java"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "jdk-27*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

; 4. Cek environment variable standar JAVA_HOME
#if FoundPath == ""
  #expr EnvCandidate = GetEnv("JAVA_HOME")
  #if EnvCandidate != ""
    #expr EnvCandidate = RemoveBackslashUnlessRoot(EnvCandidate)
    #if FileExists(EnvCandidate + "\bin\javaw.exe")
      #expr FoundPath = EnvCandidate
    #endif
  #endif
#endif

; 5. Auto-scan lokasi instalasi JDK yang umum di Windows
#if (FoundPath == "") && DirExists("C:\Program Files\Java")
  #expr ScanBase = "C:\Program Files\Java"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "jdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#if (FoundPath == "") && DirExists("C:\Program Files\Eclipse Adoptium")
  #expr ScanBase = "C:\Program Files\Eclipse Adoptium"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "jdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#if (FoundPath == "") && DirExists("C:\Program Files\Microsoft")
  #expr ScanBase = "C:\Program Files\Microsoft"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "jdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#if (FoundPath == "") && DirExists("C:\Program Files\BellSoft")
  #expr ScanBase = "C:\Program Files\BellSoft"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#if (FoundPath == "") && DirExists("C:\Program Files\Zulu")
  #expr ScanBase = "C:\Program Files\Zulu"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "zulu*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#if (FoundPath == "") && DirExists("C:\Program Files\Amazon Corretto")
  #expr ScanBase = "C:\Program Files\Amazon Corretto"
  #for {FindHandle = FindResult = FindFirst(AddBackslash(ScanBase) + "jdk*", 16); FindResult && (FoundPath == ""); FindResult = FindNext(FindHandle)} CheckFoundDir
  #if FindHandle
    #expr FindClose(FindHandle)
  #endif
#endif

#define MyJdkPath (FoundPath != "" ? RemoveBackslashUnlessRoot(FoundPath) : "")
#if MyJdkPath == ""
  #error "JDK tidak ditemukan! Install JDK, salin ke folder GUIAPP\jdk, atau set environment variable JAVA_HOME."
#endif

[Setup]
AppId={{89D87512-7BEA-4667-8020-33901C98432D}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppPublisher={#MyAppPublisher}
DefaultDirName={localappdata}\{#MyAppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
OutputBaseFilename=RockPizza-Installer
OutputDir=Output
SetupIconFile=favicon.ico
UninstallDisplayIcon={app}\{#MyAppExeName}
SolidCompression=yes
WizardStyle=modern dynamic

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[Files]
Source: "favicon.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#MyAppExeName}"; DestDir: "{app}"; Flags: ignoreversion
Source: "dist\*"; DestDir: "{app}\dist"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "{#MyJavaFxPath}\bin\*"; DestDir: "{app}\javafx\bin"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "{#MyJavaFxPath}\lib\*"; DestDir: "{app}\javafx\lib"; Excludes: "src.zip"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "{#MyJdkPath}\*"; DestDir: "{app}\jdk"; Excludes: "jmods\*,man\*,legal\*,demo\*,lib\src.zip"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; WorkingDir: "{app}"; IconFilename: "{app}\{#MyAppExeName}"; Tasks: desktopicon
Name: "{autoprograms}\{#MyAppName}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; WorkingDir: "{app}"; IconFilename: "{app}\{#MyAppExeName}"
Name: "{autoprograms}\{#MyAppName}\Uninstall {#MyAppName}"; Filename: "{uninstallexe}"; IconFilename: "{app}\{#MyAppExeName}"

[Run]
Filename: "{app}\{#MyAppExeName}"; WorkingDir: "{app}"; Description: "{cm:LaunchProgram,{#DoubleAmp(MyAppName)}}"; Flags: nowait postinstall skipifsilent