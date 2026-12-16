@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"

if not exist "jars\cloudsim-3.0.3.jar" (
    echo [ERROR] Missing local library: jars\cloudsim-3.0.3.jar
    echo Please ensure the jars folder is intact inside SecureCloud_Project.
    exit /b 1
)

if not exist "resources\securecloud_topology.brite" (
    echo [ERROR] Missing topology file: resources\securecloud_topology.brite
    exit /b 1
)

where javac >nul 2>&1
if %errorlevel% neq 0 (
    echo [ERROR] javac not found in PATH. Please install JDK and add it to PATH.
    exit /b 1
)

if not exist bin mkdir bin
if not exist output mkdir output

set "CP=jars\cloudsim-3.0.3.jar;jars\commons-math-4.0-beta1\*;jars\*"

echo [1/2] Compiling SecureCloud CloudSim 3.0.3 project using local jars...
javac -encoding UTF-8 -cp "%CP%" -d bin ^
  src\securecloud\config\SecureCloudConfig.java ^
  src\securecloud\network\TopologySetup.java ^
  src\securecloud\network\ServiceAwareBroker.java ^
  src\securecloud\policies\VmAllocationPolicyFirstFit.java ^
  src\securecloud\policies\VmAllocationPolicyBestFit.java ^
  src\securecloud\policies\VmAllocationPolicyWorstFit.java ^
  src\securecloud\cost\CostCalculator.java ^
  src\securecloud\reporting\SimulationMetrics.java ^
  src\securecloud\reporting\CsvExporter.java ^
  src\securecloud\SecureCloudSimulation.java

if %errorlevel% neq 0 (
    echo [ERROR] Compilation failed with exit code %errorlevel%.
    exit /b %errorlevel%
)

echo [2/2] Running SecureCloud Simulation...
java -cp "bin;%CP%" securecloud.SecureCloudSimulation
set "RUN_EXIT=%errorlevel%"
if %RUN_EXIT% neq 0 (
    echo [ERROR] Simulation failed with exit code %RUN_EXIT%.
    exit /b %RUN_EXIT%
)

exit /b 0
