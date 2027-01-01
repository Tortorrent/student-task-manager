$ErrorActionPreference = "Stop"

$repoDir = Split-Path -Parent $PSScriptRoot
$desktopDir = [Environment]::GetFolderPath("Desktop")
$shortcutPath = Join-Path $desktopDir "Student Task Manager.lnk"
$vbsPath = Join-Path $repoDir "launch-desktop.vbs"
$iconPath = Join-Path $repoDir "assets\student-task-manager.ico"

if (-not (Test-Path $vbsPath)) {
    throw "Missing launcher script: $vbsPath"
}
if (-not (Test-Path $iconPath)) {
    throw "Missing desktop icon file: $iconPath"
}

$wsh = New-Object -ComObject WScript.Shell
$shortcut = $wsh.CreateShortcut($shortcutPath)
$shortcut.TargetPath = "$env:SystemRoot\System32\wscript.exe"
$shortcut.Arguments = "`"$vbsPath`""
$shortcut.WorkingDirectory = $repoDir
$shortcut.IconLocation = "$iconPath,0"
$shortcut.Description = "Student Task Manager: JavaFX desktop coursework and deadline organizer"
$shortcut.Save()

Write-Output "Created Windows Desktop shortcut: $shortcutPath"
Write-Output "Icon: $iconPath"
