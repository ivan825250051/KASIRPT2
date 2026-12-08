#define MyAppName "Rock Pizza"
#define MyAppVersion "1.0.6"
#define MyAppPublisher "Ivan et all"
#define MyAppExeName "RockPizza.exe"
#define DoubleAmp(Value) StringChange(Value, "&", "&&")
#define EscapeConstArgument(Value) StringChange(StringChange(StringChange(Value, "%", "%25"), ",", "%2c"), "}", "%7d")

#define MyProjectPath "C:\Users\ASUS\Documents\#Semester3\Tugas\Pemrograman Berbasis Objek\Pertemuan 16 (UAS)\GUIAPP"
#define MyJavaFxPath "C:\javafx-sdk-27.0.1"
#define MyJdkPath "C:\Program Files\Java\jdk-27.0.1.0.3"

[Setup]
AppId={{89D87512-7BEA-4667-8020-33901C98432D}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppPublisher={#MyAppPublisher}
DefaultDirName={localappdata}\{#MyAppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
OutputBaseFilename=RockPizza-Installer
SetupIconFile={#MyProjectPath}\favicon.ico
UninstallDisplayIcon={app}\{#MyAppExeName}
SolidCompression=yes
WizardStyle=modern dynamic

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[Files]
Source: "{#MyProjectPath}\favicon.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#MyProjectPath}\{#MyAppExeName}"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#MyProjectPath}\dist\*"; DestDir: "{app}\dist"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "{#MyJavaFxPath}\bin\*"; DestDir: "{app}\javafx\bin"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "{#MyJavaFxPath}\lib\*"; DestDir: "{app}\javafx\lib"; Excludes: "src.zip"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "{#MyJdkPath}\*"; DestDir: "{app}\jdk"; Excludes: "jmods\*,man\*,legal\*,demo\*,lib\src.zip"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; WorkingDir: "{app}"; IconFilename: "{app}\{#MyAppExeName}"; Tasks: desktopicon
Name: "{autoprograms}\{#MyAppName}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; WorkingDir: "{app}"; IconFilename: "{app}\{#MyAppExeName}"
Name: "{autoprograms}\{#MyAppName}\Uninstall {#MyAppName}"; Filename: "{uninstallexe}"; IconFilename: "{app}\{#MyAppExeName}"

[Run]
Filename: "{app}\{#MyAppExeName}"; WorkingDir: "{app}"; Description: "{cm:LaunchProgram,{#DoubleAmp(MyAppName)}}"; Flags: nowait postinstall skipifsilent