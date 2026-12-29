@echo off
chcp 65001 >nul
title Bloqueador de Chamadas - instalar pelo cabo USB
cd /d "%~dp0"
echo.
echo  Instala o Bloqueador de Chamadas pelo cabo USB (o Play Protect nao bloqueia
echo  instalacao feita pelo computador) e ja libera os numeros nao salvos.
echo.
echo  ANTES, no celular:
echo   1. Configuracoes ^> Sobre o telefone ^> Informacoes do software ^> toque 7 vezes
echo      em "Numero de compilacao" (Vivo: "Versao do software") para liberar as
echo      Opcoes do desenvolvedor.
echo   2. Samsung: Configuracoes ^> Seguranca e privacidade ^> "Bloqueador automatico"
echo      ^> DESLIGUE (senao ele barra o cabo).
echo   3. Opcoes do desenvolvedor ^> ligue "Depuracao USB".
echo   4. Conecte o cabo. No celular, toque em "Permitir" na pergunta da depuracao.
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
set APK=
for %%f in (BloqueadorChamadas-v*-debug.apk) do set APK=%%f
if "%APK%"=="" (
  echo  Nao achei o APK nesta pasta.
  pause & exit /b 1
)
echo  Esperando o celular... (se demorar, confira o cabo e o "Permitir" no celular)
"%ADB%" wait-for-device
echo  Instalando %APK% ... (se o celular perguntar algo, toque em Instalar/Permitir)
"%ADB%" install -r "%APK%"
if errorlevel 1 (
  echo.
  echo  A INSTALACAO FALHOU. Veja a mensagem acima e me envie uma foto dela.
  pause & exit /b 1
)
"%ADB%" shell appops set br.com.eletronik.bloqueador RECEIVE_SENSITIVE_NOTIFICATIONS allow
"%ADB%" shell cmd notification allow_listener br.com.eletronik.bloqueador/br.com.eletronik.bloqueador.service.BloqueadorService
"%ADB%" shell dumpsys deviceidle whitelist +br.com.eletronik.bloqueador >nul
"%ADB%" shell am start -n br.com.eletronik.bloqueador/.ui.MainActivity >nul
echo.
echo  PRONTO! O app abriu no celular com notificacoes, bateria e numeros
echo  liberados (confira os tres verdes na tela Inicio). Depois pode desligar a Depuracao USB (e religar o Bloqueador
echo  automatico na Samsung).
pause
