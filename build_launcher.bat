@echo off
title Build RockPizza.exe
cd /d "%~dp0"

echo ================================================
echo        BUILD LAUNCHER ROCKPIZZA.EXE
echo ================================================
echo.

set "CSC=%WINDIR%\Microsoft.NET\Framework64\v4.0.30319\csc.exe"
if not exist "%CSC%" set "CSC=%WINDIR%\Microsoft.NET\Framework\v4.0.30319\csc.exe"

if not exist "%CSC%" (
    echo [ERROR] Compiler .NET Framework ^(csc.exe^) tidak ditemukan di Windows.
    pause
    exit /b 1
)

if not exist "favicon.ico" (
    echo [ERROR] File favicon.ico tidak ditemukan di folder proyek!
    pause
    exit /b 1
)

echo [1/2] Menyiapkan kode launcher...
set "SELF=%~f0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$lines = Get-Content -LiteralPath $env:SELF; $idx = [Array]::IndexOf($lines, '::===CSHARP_START==='); $lines[($idx+1)..($lines.Length-1)] | Set-Content -LiteralPath 'RockPizzaLauncher.cs' -Encoding UTF8"

if not exist "RockPizzaLauncher.cs" (
    echo [ERROR] Gagal membuat file sumber sementara RockPizzaLauncher.cs.
    pause
    exit /b 1
)

echo [2/2] Mengompilasi RockPizza.exe dengan ikon favicon.ico...
"%CSC%" /nologo /target:winexe /optimize+ /win32icon:"favicon.ico" /reference:System.Windows.Forms.dll /out:"RockPizza.exe" "RockPizzaLauncher.cs"
set "BUILD_ERR=%ERRORLEVEL%"

del /f /q "RockPizzaLauncher.cs" >nul 2>&1

if not "%BUILD_ERR%"=="0" (
    echo.
    echo [ERROR] Gagal mengompilasi RockPizza.exe!
    pause
    exit /b 1
)

echo.
echo ================================================
echo [SUKSES] RockPizza.exe berhasil dibuat!
echo ================================================
echo.
set /p "RUN_APP=Ingin langsung uji jalankan RockPizza.exe? (Y/N): "
if /i "%RUN_APP%"=="Y" start "" "RockPizza.exe"
exit /b 0

::===CSHARP_START===
using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Windows.Forms;

[assembly: AssemblyTitle("Rock Pizza")]
[assembly: AssemblyDescription("Aplikasi Kasir dan POS Rock Pizza")]
[assembly: AssemblyCompany("Ivan et all")]
[assembly: AssemblyProduct("Rock Pizza")]
[assembly: AssemblyVersion("1.0.5.0")]
[assembly: AssemblyFileVersion("1.0.5.0")]

internal static class RockPizzaLauncher {
    [STAThread]
    private static void Main() {
        string baseDir = AppDomain.CurrentDomain.BaseDirectory.TrimEnd('\\');

        string javawPath = Path.Combine(baseDir, "jdk", "bin", "javaw.exe");
        if (!File.Exists(javawPath)) {
            string devJavaw = @"C:\Program Files\Java\jdk-27.0.1.0.3\bin\javaw.exe";
            javawPath = File.Exists(devJavaw) ? devJavaw : "javaw.exe";
        }

        string jfxLib = Path.Combine(baseDir, "javafx", "lib");
        string jfxBin = Path.Combine(baseDir, "javafx", "bin");
        if (!Directory.Exists(jfxLib)) {
            jfxLib = @"C:\javafx-sdk-27.0.1\lib";
            jfxBin = @"C:\javafx-sdk-27.0.1\bin";
        }

        if (!Directory.Exists(jfxLib)) {
            MessageBox.Show(
                "Folder library JavaFX tidak ditemukan:\n" + jfxLib,
                "Rock Pizza",
                MessageBoxButtons.OK,
                MessageBoxIcon.Error
            );
            return;
        }

        string distDir = Path.Combine(baseDir, "dist");
        string jarPath = Path.Combine(distDir, "RockPizzaPOS.jar");
        if (!File.Exists(jarPath)) {
            MessageBox.Show(
                "File aplikasi tidak ditemukan:\n" + jarPath,
                "Rock Pizza",
                MessageBoxButtons.OK,
                MessageBoxIcon.Error
            );
            return;
        }

        string distLibDir = Path.Combine(distDir, "lib");
        string classPath = distDir + @"\*;" + distLibDir + @"\*";
        string args = string.Format(
            "--module-path \"{0}\" --add-modules javafx.controls,javafx.fxml -cp \"{1}\" main.java.view.Main",
            jfxLib,
            classPath
        );

        try {
            ProcessStartInfo psi = new ProcessStartInfo();
            psi.FileName = javawPath;
            psi.Arguments = args;
            psi.WorkingDirectory = baseDir;
            psi.UseShellExecute = false;
            psi.CreateNoWindow = true;

            if (Directory.Exists(jfxBin)) {
                string currentPath = psi.EnvironmentVariables["PATH"] ?? "";
                psi.EnvironmentVariables["PATH"] = jfxBin + ";" + currentPath;
            }

            Process.Start(psi);
        } catch (Exception ex) {
            MessageBox.Show(
                "Gagal menjalankan Rock Pizza:\n" + ex.Message,
                "Rock Pizza",
                MessageBoxButtons.OK,
                MessageBoxIcon.Error
            );
        }
    }
}