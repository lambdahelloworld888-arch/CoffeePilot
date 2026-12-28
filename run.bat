@echo off
chcp 65001 >nul
cd /d "%~dp0"

if not exist "target\cafe-pos.jar" (
    echo [1/2] First run, building project...
    call mvn -q -DskipTests package
    if errorlevel 1 (
        echo.
        echo Build failed. Please make sure JDK 17+ ^(verified: JDK 25^) and Maven 3.8+
        echo ^(verified: Maven 3.9.16^) are installed and JAVA_HOME is configured.
        pause
        exit /b 1
    )
)

echo [2/2] Starting MaiSui Cafe...
java -jar target\cafe-pos.jar
if errorlevel 1 pause
