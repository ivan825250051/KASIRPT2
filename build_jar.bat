@echo off
title Build RockPizzaPOS.jar
cd /d "%~dp0"

set "JDK=C:\Program Files\Java\jdk-27.0.1.0.3\bin"
set "JFX=C:\javafx-sdk-27.0.1\lib"

echo ================================================
echo        BUILD ROCK PIZZA POS (.JAR)
echo ================================================
echo.

if not exist "%JDK%\javac.exe" (
    echo [ERROR] JDK tidak ditemukan di: %JDK%
    echo Pastikan path JDK sudah sesuai.
    pause
    exit /b 1
)

if not exist "%JFX%" (
    echo [ERROR] JavaFX SDK tidak ditemukan di: %JFX%
    echo Pastikan path JavaFX sudah sesuai.
    pause
    exit /b 1
)

if not exist "dist" mkdir "dist"

if exist "dist\RockPizzaPOS.jar" (
    del /f /q "dist\RockPizzaPOS.jar" >nul 2>&1
    if exist "dist\RockPizzaPOS.jar" (
        echo [ERROR] File dist\RockPizzaPOS.jar sedang dipakai.
        echo Tutup aplikasi Rock Pizza terlebih dahulu lalu jalankan ulang script ini.
        pause
        exit /b 1
    )
)

echo [1/5] Membersihkan folder bin...
if exist "bin" rmdir /s /q "bin"
mkdir "bin"

echo [2/5] Mengumpulkan seluruh file .java di src...
if exist "sources.txt" del /f /q "sources.txt"
for /r "src" %%F in (*.java) do call :append_source "%%F"

if not exist "sources.txt" (
    echo [ERROR] Tidak ada file .java yang ditemukan di folder src.
    pause
    exit /b 1
)

echo [3/5] Mengompilasi kode Java ke folder bin...
"%JDK%\javac.exe" -encoding UTF8 --module-path "%JFX%" --add-modules javafx.controls,javafx.fxml -cp "dist\*;lib\*" -d "bin" @sources.txt
if errorlevel 1 (
    echo.
    echo [ERROR] Kompilasi gagal! Periksa pesan error di atas.
    if exist "sources.txt" del /f /q "sources.txt"
    pause
    exit /b 1
)
del /f /q "sources.txt"

echo [4/5] Menyalin folder resources ke bin...
if exist "src\resources" (
    xcopy /s /e /y /i "src\resources" "bin\resources" >nul
)

echo [5/5] Membuat MANIFEST.MF dan mengemas dist\RockPizzaPOS.jar...
echo Manifest-Version: 1.0> MANIFEST.MF
echo Main-Class: main.java.view.Main>> MANIFEST.MF
echo Class-Path: .>> MANIFEST.MF
for %%F in (dist\*.jar) do if /i not "%%~nxF"=="RockPizzaPOS.jar" echo(  %%~nxF>> MANIFEST.MF
echo.>> MANIFEST.MF

"%JDK%\jar.exe" cfm "dist\RockPizzaPOS.jar" "MANIFEST.MF" -C "bin" .
if errorlevel 1 (
    echo.
    echo [ERROR] Gagal mengemas file JAR!
    if exist "MANIFEST.MF" del /f /q "MANIFEST.MF"
    pause
    exit /b 1
)
del /f /q "MANIFEST.MF"

echo.
echo ================================================
echo [SUKSES] dist\RockPizzaPOS.jar berhasil dibuat!
echo ================================================
echo.
set /p "RUN_APP=Ingin langsung uji jalankan aplikasi lewat RockPizza.exe? (Y/N): "
if /i "%RUN_APP%"=="Y" (
    if exist "RockPizza.exe" (
        start "" "RockPizza.exe"
    ) else (
        echo [INFO] File RockPizza.exe tidak ditemukan. Jalankan build_launcher.bat dulu.
        pause
    )
)
exit /b 0

:append_source
set "SRC_FILE=%~1"
set "SRC_FILE=%SRC_FILE:\=/%"
echo "%SRC_FILE%">> sources.txt
exit /b 0