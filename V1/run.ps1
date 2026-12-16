$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

if (-not (Test-Path "jars\cloudsim-3.0.3.jar")) {
    Write-Error "Missing local library: jars\cloudsim-3.0.3.jar. Ensure the jars folder exists inside SecureCloud_Project."
    exit 1
}

if (-not (Test-Path "resources\securecloud_topology.brite")) {
    Write-Error "Missing topology file: resources\securecloud_topology.brite"
    exit 1
}

if (-not (Get-Command javac -ErrorAction SilentlyContinue)) {
    Write-Error "javac not found in PATH. Please install a JDK and add it to PATH."
    exit 1
}

New-Item -ItemType Directory -Force -Path bin, output | Out-Null

$cp = "jars\cloudsim-3.0.3.jar;jars\commons-math-4.0-beta1\*;jars\*"
$sources = Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { $_.FullName }

Write-Host "[1/2] Compiling SecureCloud CloudSim 3.0.3 project using local jars..."
& javac -encoding UTF-8 -cp $cp -d bin $sources
if ($LASTEXITCODE -ne 0) {
    Write-Error "Compilation failed with exit code $LASTEXITCODE."
    exit $LASTEXITCODE
}

Write-Host "[2/2] Running SecureCloud Simulation..."
& java -cp "bin;$cp" securecloud.SecureCloudSimulation
if ($LASTEXITCODE -ne 0) {
    Write-Error "Simulation failed with exit code $LASTEXITCODE."
    exit $LASTEXITCODE
}

exit 0
