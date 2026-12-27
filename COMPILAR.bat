@echo off
setlocal EnableExtensions
title Telequinesis - compilar
cd /d "%~dp0"
if not exist "%~dp0gradlew.bat" goto sin_extraer

rem Se trabaja en una carpeta sin acentos ni espacios: Forge falla si la ruta los tiene.
set "TRABAJO=%PUBLIC%\telequinesis-compilar"
set "JDK=%TRABAJO%\jdk17"
if not exist "%TRABAJO%" mkdir "%TRABAJO%"

echo.
echo  ============================================
echo   TELEQUINESIS - compilador automatico
echo   La primera vez descarga Java 17, Gradle y
echo   Forge desde sus sitios oficiales.
echo   Tarda varios minutos. No cierres la ventana.
echo  ============================================
echo.

if exist "%JDK%\bin\javac.exe" goto tiene_java
echo [1/3] Descargando Java 17 (Eclipse Temurin)...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $ProgressPreference='SilentlyContinue'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; $z='%TRABAJO%\jdk17.zip'; $x='%TRABAJO%\jdk_tmp'; Invoke-WebRequest -UseBasicParsing 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile $z; if (Test-Path $x) { Remove-Item $x -Recurse -Force }; Expand-Archive $z $x -Force; $d = @(Get-ChildItem $x -Directory)[0]; Move-Item $d.FullName '%JDK%'; Remove-Item $z; Remove-Item $x -Recurse -Force"
if not exist "%JDK%\bin\javac.exe" goto error_java

:tiene_java
set "JAVA_HOME=%JDK%"
set "PATH=%JDK%\bin;%PATH%"
set "GRADLE_USER_HOME=%TRABAJO%\gradle"

echo [2/3] Preparando archivos...
robocopy "%~dp0." "%TRABAJO%\proyecto" /MIR /XD build .gradle run LISTO .git /NFL /NDL /NJH /NJS /NP >nul
if errorlevel 8 goto error
cd /d "%TRABAJO%\proyecto"

echo [3/3] Compilando...
call gradlew.bat build --no-daemon --console=plain
if errorlevel 1 goto error

if not exist "%~dp0LISTO" mkdir "%~dp0LISTO"
copy /y "build\libs\*.jar" "%~dp0LISTO\" >nul
echo.
echo  LISTO. El mod esta en la carpeta LISTO.
echo.
if not exist "%APPDATA%\.minecraft" goto fin
choice /c SN /m "Quieres copiarlo a tu carpeta de mods (quita la version anterior de este mod)"
if errorlevel 2 goto fin
if not exist "%APPDATA%\.minecraft\mods" mkdir "%APPDATA%\.minecraft\mods"
del /q "%APPDATA%\.minecraft\mods\telequinesis-1.20.1-*.jar" >nul 2>nul
copy /y "build\libs\*.jar" "%APPDATA%\.minecraft\mods\" >nul
echo  Copiado. Abre Minecraft con el perfil de Forge 1.20.1.
goto fin

:sin_extraer
echo.
echo  Primero extrae TODO el .zip en una carpeta y abre COMPILAR.bat desde ahi.
goto fin

:error_java
echo.
echo  No se pudo descargar Java 17. Revisa tu internet y vuelve a intentar.
goto fin

:error
echo.
echo  Algo fallo al compilar. Copia el texto de arriba y mandaselo a Claude.

:fin
echo.
pause
