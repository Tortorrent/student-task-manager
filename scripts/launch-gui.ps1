$ErrorActionPreference = "Stop"

$repoDir = Split-Path -Parent $PSScriptRoot
Set-Location $repoDir

function Find-JavaW {
    $cmd = Get-Command javaw.exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    if ($env:JAVA_HOME) {
        $candidate = Join-Path $env:JAVA_HOME "bin\javaw.exe"
        if (Test-Path $candidate) { return $candidate }
    }

    $patterns = @(
        "C:\Program Files\Eclipse Adoptium\jdk-21*",
        "C:\Program Files\Java\jdk-21*",
        "C:\Program Files\Microsoft\jdk-21*",
        "C:\Program Files\Eclipse Adoptium\jdk-*",
        "C:\Program Files\Java\jdk-*"
    )
    foreach ($pattern in $patterns) {
        $dirs = Get-ChildItem -Path $pattern -Directory -ErrorAction SilentlyContinue | Sort-Object Name -Descending
        foreach ($d in $dirs) {
            $candidate = Join-Path $d.FullName "bin\javaw.exe"
            if (Test-Path $candidate) { return $candidate }
        }
    }
    return $null
}

$javaw = Find-JavaW
if (-not $javaw) {
    Add-Type -AssemblyName PresentationFramework
    [System.Windows.MessageBox]::Show(
        "Java 21 or newer was not found on this machine. Install JDK 21 and try again.",
        "Student Task Manager",
        [System.Windows.MessageBoxButton]::OK,
        [System.Windows.MessageBoxImage]::Error
    ) | Out-Null
    exit 1
}

$jarPath = Join-Path $repoDir "target\student-task-manager-1.0.0.jar"
$m2OpenJfx = Join-Path $env:USERPROFILE ".m2\repository\org\openjfx"

$fxJars = @()
if (Test-Path $m2OpenJfx) {
    $fxJars = Get-ChildItem -Recurse $m2OpenJfx -Filter "*21.0.5*.jar" -ErrorAction SilentlyContinue | ForEach-Object FullName
}

if (-not (Test-Path $jarPath) -or $fxJars.Count -lt 4) {
    & (Join-Path $repoDir "run.bat") build | Out-Null
    if (Test-Path $m2OpenJfx) {
        $fxJars = Get-ChildItem -Recurse $m2OpenJfx -Filter "*21.0.5*.jar" -ErrorAction SilentlyContinue | ForEach-Object FullName
    }
}

$modulePath = $fxJars -join ";"
$argList = @(
    "--module-path", $modulePath,
    "--add-modules", "javafx.controls",
    "-cp", $jarPath,
    "com.example.studenttaskmanager.Launcher"
)

Start-Process -FilePath $javaw -ArgumentList $argList -WorkingDirectory $repoDir
