@echo off
title Kite Kopru
cd /d "%~dp0"
if not exist node_modules (
  echo Bagimliliklar kuruluyor...
  call npm install --no-fund --no-audit
)
node src\index.js
pause
