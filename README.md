# Bloqueador de Chamadas

App Android em português que **recusa sozinho as chamadas de voz e vídeo do WhatsApp e do WhatsApp Business** e manda ao contato uma mensagem avisando que você não atende chamadas.

> Projeto independente, sem nenhuma ligação com o WhatsApp ou a Meta.
> Não usa acessibilidade, root nem APIs não oficiais: só lê as notificações do próprio aparelho.

## O que faz

- Recusa chamadas recebidas do **WhatsApp**, do **WhatsApp Business** ou dos dois (você escolhe).
- Pode recusar sempre ou **só em certos horários** (por dia da semana).
- **Contatos liberados**: chamadas deles tocam normalmente.
- **Aviso automático** (texto editável): vai só para quem teve a chamada recusada nas últimas 12 h, no máximo uma vez a cada 12 h por contato, e **nunca em grupos**.
- **Histórico** de chamadas recusadas e avisos enviados.
- **Modo diagnóstico** que registra a estrutura das notificações do WhatsApp (sem o texto das mensagens) e pode ser exportado.
- Guia de economia de bateria para Samsung e Vivo.
- Tudo fica **só no aparelho**: o app não tem permissão de internet.

## Como funciona

Um `NotificationListenerService` identifica a notificação de chamada recebida (`CATEGORY_CALL` / `CallStyle`) e aciona o `declineIntent` dela ou o botão **Recusar**. Ele nunca aciona "Atender". O aviso é enviado pela resposta rápida (`RemoteInput`) de uma notificação de mensagem do mesmo contato.

Por isso o aviso só sai quando o contato manda uma mensagem (ou já tinha uma na tela): o Android não permite iniciar uma conversa no WhatsApp sem ela.

## Requisitos

- Android 10 ou mais novo.
- Verificado no emulador (Android 15). Instalado no Galaxy S26 Ultra e no Vivo X300 FE (Android 17); teste com chamada real ainda pendente.

## Instalar

Baixe em [Releases](../../releases) o `BloqueadorChamadas-v*-debug.apk`.

O **Play Protect costuma bloquear** a instalação direta porque o app lê notificações. O jeito mais fácil é instalar pelo cabo, a partir de um PC com Windows:

1. No celular, ative as **Opções do desenvolvedor** e a **Depuração USB**. No Samsung, desligue antes o **Bloqueador automático** (Configurações → Segurança e privacidade).
2. Instale o [Android Platform Tools](https://developer.android.com/tools/releases/platform-tools) (adb) e deixe o `adb` no PATH.
3. Ponha o APK e o `instalar-no-celular.bat` na mesma pasta, ligue o celular no cabo e dê dois cliques no `.bat`.
4. Aceite o "Permitir depuração USB?" no celular.

O `.bat` instala o app e já libera o acesso às notificações, a bateria sem restrição e os números não salvos.

### Números não salvos (Android 15 ou mais novo)

A partir do Android 15, notificações que parecem ter um código (como o título "+55 11 91234-5678") chegam aos apps **sem o nome e sem os botões**. Assim o app não consegue recusar chamadas de números que não estão nos contatos. O `instalar-no-celular.bat` já resolve isso. Se precisar fazer de novo, use o `liberar-numeros.bat`, que roda:

```
adb shell appops set br.com.eletronik.bloqueador RECEIVE_SENSITIVE_NOTIFICATIONS allow
```

A liberação continua valendo nas atualizações, mas se perde se você desinstalar o app.

## Compilar

Precisa do JDK 17+ e do Android SDK (compileSdk 35).

```
gradlew :app:testDebugUnitTest :app:assembleDebug
```

O APK sai em `app/build/outputs/apk/debug/`.

## Licença

[MIT](LICENSE)
