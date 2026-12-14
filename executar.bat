@echo off
setlocal

set "APP_JAR=%~dp0target\esus-backup-transfer-1.0.0.jar"
set "JAVA_EXE="

if not exist "%APP_JAR%" (
    echo JAR nao encontrado: "%APP_JAR%"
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
