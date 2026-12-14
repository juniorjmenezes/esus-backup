@echo off
setlocal

rem Usa o JAR gerado pelo Maven, qualquer que seja a versao (ignora o *-shaded.jar).
set "APP_JAR="
for %%F in ("%~dp0target\esus-backup-transfer-*.jar") do (
    echo %%~nxF | findstr /i /c:"-shaded" >nul || set "APP_JAR=%%~fF"
)
set "JAVA_EXE="

if not defined APP_JAR (
    echo JAR nao encontrado em "%~dp0target". Rode "mvn package" antes.
    pause
    exit /b 1
)

if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if not defined JAVA_EXE if exist "%LOCALAPPDATA%\Programs\Temurin-17\bin\java.exe" set "JAVA_EXE=%LOCALAPPDATA%\Programs\Temurin-17\bin\java.exe"

if not defined JAVA_EXE (
    for /f "delims=" %%J in ('where java 2^>nul') do (
        set "JAVA_EXE=%%J"
        goto java_found
    )
)

:java_found
if not defined JAVA_EXE (
    echo Java nao encontrado. Instale o Java 17 ou defina JAVA_HOME.
    pause
    exit /b 1
)

echo Iniciando com: "%JAVA_EXE%"
"%JAVA_EXE%" -jar "%APP_JAR%"
if errorlevel 1 pause
