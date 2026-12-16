@echo off
setlocal
title NutriVida - Backend de demostracion
cd /d "%~dp0"
echo Inicia MySQL desde XAMPP antes de continuar.
echo Manten abierta esta ventana mientras usas NutriVida.
echo.
where node >nul 2>nul
if errorlevel 1 (
  echo Falta Node.js en el PATH. Instala Node.js 20 o posterior y vuelve a abrir esta ventana.
  pause
  exit /b 1
)
node iniciar.mjs --demo
if errorlevel 1 (
  echo.
  echo Revisa el mensaje anterior y los archivos de la carpeta local.
  pause
  exit /b 1
)
endlocal
