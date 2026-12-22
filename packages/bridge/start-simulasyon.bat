@echo off
title Kite Kopru (SIMULASYON)
cd /d "%~dp0"
if not exist node_modules call npm install --no-fund --no-audit
set MOCK_TIME=2
node src\index.js --mock
pause
