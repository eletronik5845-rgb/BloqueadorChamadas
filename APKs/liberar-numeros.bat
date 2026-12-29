@echo off
chcp 65001 >nul
title Bloqueador de Chamadas - liberar numeros nao salvos
echo.
echo  Libera o Bloqueador de Chamadas para ver chamadas de numeros nao salvos
echo  (Android 15 ou mais novo). So precisa fazer uma vez por celular.
echo  Se desinstalar o app, faca de novo. Atualizar o app NAO apaga.
echo.
echo  1. No celular: Configuracoes ^> Opcoes do desenvolvedor ^> ligue "Depuracao USB".
echo  2. Conecte o cabo USB e, no celular, toque em "Permitir" se aparecer a pergunta.
echo.
pause
set ADB=%USERPROFILE%\android-sdk\platform-tools\adb.exe
if not exist "%ADB%" set ADB=adb
rem fecha copias do adb que possam estar segurando o celular
set ANDROID_ADB_SERVER_PORT=5041
"%ADB%" kill-server >nul 2>&1
set ANDROID_ADB_SERVER_PORT=
"%ADB%" kill-server >nul 2>&1
"%ADB%" start-server >nul 2>&1
"%ADB%" wait-for-device
"%ADB%" shell appops set br.com.eletronik.bloqueador RECEIVE_SENSITIVE_NOTIFICATIONS allow
if errorlevel 1 (
  echo.
  echo  NAO DEU CERTO. Confira se o app esta instalado e se a depuracao USB foi permitida.
  pause
  exit /b 1
)
"%ADB%" shell appops get br.com.eletronik.bloqueador RECEIVE_SENSITIVE_NOTIFICATIONS
echo.
echo  PRONTO! Abra o app: "Numeros nao salvos" deve aparecer como Liberado.
echo  Depois pode desligar a Depuracao USB.
pause
