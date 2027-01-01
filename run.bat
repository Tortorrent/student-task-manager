@echo off
setlocal enabledelayedexpansion

set "CMD=%~1"
if "%CMD%"=="" set "CMD=run"

if /i "%CMD%"=="help" goto :usage
if /i "%CMD%"=="-h" goto :usage
if /i "%CMD%"=="--help" goto :usage

rem Ensure JAVA_HOME or java on PATH is available
where java >nul 2>&1
if errorlevel 1 (
    if defined JAVA_HOME (
        set "PATH=%JAVA_HOME%\bin;%PATH%"
    ) else (
        for /d %%D in ("C:\Program Files\Eclipse Adoptium\jdk-21*" "C:\Program Files\Java\jdk-21*" "C:\Program Files\Microsoft\jdk-21*") do (
            if exist "%%~D\bin\java.exe" (
                set "JAVA_HOME=%%~D"
                set "PATH=%%~D\bin;%PATH%"
            )
        )
    )
)

where java >nul 2>&1
if errorlevel 1 (
    echo [Error] Java 21+ not found on PATH or JAVA_HOME. Install JDK 21 or newer and retry.
    exit /b 1
)

rem Prefer global mvn if installed, otherwise fall back to bundled Maven Wrapper
set "MVN_CMD=mvnw.cmd"
where mvn >nul 2>&1
if not errorlevel 1 set "MVN_CMD=mvn"

if /i "%CMD%"=="test" (
    call %MVN_CMD% -B clean test
    exit /b !errorlevel!
)

if /i "%CMD%"=="build" (
    call %MVN_CMD% -B clean package -DskipTests
    exit /b !errorlevel!
)

if /i "%CMD%"=="clean" (
    call %MVN_CMD% -B clean
    exit /b !errorlevel!
)

if /i "%CMD%"=="demo" (
    set "DEMO_FILE=%TEMP%\stm-demo-tasks.tsv"
    copy /y "src\main\resources\sample-data\sample-tasks.tsv" "!DEMO_FILE!" >nul
    echo Launching Student Task Manager with sample dataset: !DEMO_FILE!
    call %MVN_CMD% -B javafx:run "-Dstudenttaskmanager.file=!DEMO_FILE!"
    exit /b !errorlevel!
)

if /i "%CMD%"=="shortcut" (
    powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\create-desktop-shortcut.ps1"
    exit /b !errorlevel!
)

if /i "%CMD%"=="run" (
    call %MVN_CMD% -B javafx:run
    exit /b !errorlevel!
)

echo [Error] Unknown command: %CMD%
goto :usage

:usage
echo Usage: run.bat [command]
echo.
echo Commands:
echo   run       Launch the JavaFX desktop application (default)
echo   demo      Launch the app preloaded with a copy of sample-tasks.tsv
echo   shortcut  Create a Desktop shortcut with the custom app icon
echo   test      Run all 24 headless JUnit 5 unit tests
echo   build     Compile and package the application JAR
echo   clean     Remove Maven build outputs
exit /b 0
