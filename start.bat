@echo off
rem Hanjan Pairing - start backend and frontend together (double-click this file)
rem Close each window, or press Ctrl+C in it, to stop that server.
cd /d "%~dp0"
start "Hanjan Backend (8080)" cmd /k "cd /d backend && gradlew.bat bootRun"
start "Hanjan Frontend (5173)" cmd /k "cd /d frontend && npm run dev"
echo Backend and frontend are starting in two new windows.
echo Open http://localhost:5173 after the backend shows "Started HanjanApplication".
timeout /t 5 >nul
