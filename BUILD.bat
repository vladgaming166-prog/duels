@echo off
setlocal EnableExtensions EnableDelayedExpansion
cd /d "%~dp0"

echo ============================================
echo   DUELS - BlazeMC Network build
echo ============================================
echo.

where java >nul 2>nul
if errorlevel 1 (
    echo [EROARE] Java nu a fost gasit in PATH.
    echo Instaleaza JDK 25+ si incearca din nou.
    exit /b 1
)

echo [1/4] Verificare Java...
java -version
echo.

for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do (
    set JAVA_VER=%%v
)
echo Versiune detectata: %JAVA_VER%
echo.

where mvn >nul 2>nul
if errorlevel 1 (
    echo [EROARE] Maven nu a fost gasit in PATH.
    echo Instaleaza Apache Maven 3.8+ si incearca din nou.
    exit /b 1
)

echo [2/4] Maven clean package...
call mvn -B clean package
if errorlevel 1 (
    echo.
    echo [EROARE] Build-ul Maven a esuat.
    exit /b 1
)

echo.
echo [3/4] Pregatire folder dist...
if not exist "dist" mkdir dist
del /q dist\DUELS-*.jar 2>nul

echo [4/4] Copiere JAR final...
if exist "target\DUELS-1.2.0.jar" (
    copy /Y "target\DUELS-1.2.0.jar" "dist\DUELS-1.2.0.jar" >nul
) else (
    echo [EROARE] JAR-ul final nu a fost gasit in target\.
    exit /b 1
)

echo.
echo ============================================
echo   Build reusit
echo   JAR: dist\DUELS-1.2.0.jar
echo ============================================
exit /b 0
