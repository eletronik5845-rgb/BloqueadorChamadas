package br.com.eletronik.bloqueador.service

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import br.com.eletronik.bloqueador.core.AvaliadorRegras
import br.com.eletronik.bloqueador.core.Decisao
import br.com.eletronik.bloqueador.core.Detector
import br.com.eletronik.bloqueador.core.InfoNotificacao
import br.com.eletronik.bloqueador.core.LimiteAviso
import br.com.eletronik.bloqueador.core.Texto
import br.com.eletronik.bloqueador.core.Tipo
import br.com.eletronik.bloqueador.data.Aviso
import br.com.eletronik.bloqueador.data.Config
import br.com.eletronik.bloqueador.data.Diagnostico
import br.com.eletronik.bloqueador.data.Registro
import br.com.eletronik.bloqueador.data.Repo
import br.com.eletronik.bloqueador.data.Resultado
import br.com.eletronik.bloqueador.ui.Permissoes
import java.time.LocalDateTime

class BloqueadorService : NotificationListenerService() {

    companion object {
        const val ESCONDIDA = "escondida pelo Android"
    }

    /** Chamadas já tratadas (chave da notificação → quando), para não recusar duas vezes a mesma. */
    private val tratadas = HashMap<String, Pair<Long, String>>() // chave → (quando, contato)

    /** Chamadas em que a recusa falhou e já foram anotadas no histórico (para não repetir a linha). */
    private val falhasAnotadas = HashMap<String, Long>()

    override fun onListenerConnected() {
        Repo.init(applicationContext)
        Repo.setServicoConectado(true)
        Diagnostico.evento(this, "serviço conectado")
        // Mensagens que já estavam na tela antes de o serviço ligar.
        try {
            activeNotifications?.forEach { if (it.packageName in Detector.PACOTES) onNotificationPosted(it) }
        } catch (_: Exception) { }
    }

    override fun onListenerDisconnected() {
        Repo.setServicoConectado(false)
        Diagnostico.evento(this, "serviço desconectado; pedindo para religar")
        requestRebind(ComponentName(this, BloqueadorService::class.java))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName !in Detector.PACOTES) return
        tratadas.remove(sbn.key)
        falhasAnotadas.remove(sbn.key)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in Detector.PACOTES) return
        Repo.init(applicationContext)
        val cfg = Repo.config.value
        try {
            val info = Extrator.extrair(sbn)
            val tipo = Detector.classificar(info)
            Diagnostico.notificacao(this, sbn, tipo)
            when (tipo) {
                Tipo.CHAMADA_RECEBIDA -> tratarChamada(sbn, info, cfg)
                Tipo.MENSAGEM -> tratarMensagem(sbn, info, cfg)
                else -> Unit // chamada em andamento/efetuada/perdida, grupo, resumo: nada a fazer
            }
        } catch (e: Exception) {
            Diagnostico.evento(this, "ERRO ao tratar notificação: ${e.javaClass.simpleName}")
        }
    }

    // ------------------------------------------------------------------ chamadas

    private fun tratarChamada(sbn: StatusBarNotification, info: InfoNotificacao, cfg: Config) {
        val agora = System.currentTimeMillis()
        tratadas.entries.removeAll { agora - it.value.first > 3 * 60_000 }
        falhasAnotadas.entries.removeAll { agora - it.value > 3 * 60_000 }
        var nome = Detector.nomeContato(info)
        // mesma notificação e mesma pessoa = só a mesma chamada sendo atualizada
        if (tratadas[sbn.key]?.second?.let { Texto.mesmoContato(it, nome) || it == nome } == true) return

        val decisao = AvaliadorRegras.decidirChamada(cfg.ligado, cfg.regras, nome, LocalDateTime.now(), sbn.packageName)
        if (decisao == Decisao.DESLIGADO) return
        tratadas[sbn.key] = agora to nome

        val video = Extrator.ehVideo(sbn)
        if (decisao != Decisao.RECUSAR) {
            val res = if (decisao == Decisao.LIBERADO) Resultado.LIBERADO else Resultado.FORA_DO_HORARIO
            Repo.registrar(Registro(pacote = sbn.packageName, contato = nome, quando = agora, video = video,
                resultado = res, detalhe = null, aviso = Aviso.NAO_SE_APLICA))
            Diagnostico.evento(this, "chamada não recusada: $res")
            return
        }

        val (res, detalhe0) = recusar(sbn.notification)
        // Android 15+: notificação com cara de código chega sem os botões e sem o nome.
        val escondida = res == Resultado.SEM_BOTAO && !Permissoes.numerosLiberados(this)
        val detalhe = if (escondida) ESCONDIDA else detalhe0
        if (escondida) nome = "Número não salvo (escondido pelo Android)"
        Diagnostico.evento(this, "recusa: $res ($detalhe)")
        if (res != Resultado.RECUSADA) {
            // O WhatsApp às vezes atualiza a notificação e só depois põe os botões: tenta de novo na próxima.
            tratadas.remove(sbn.key)
            if (falhasAnotadas.containsKey(sbn.key)) return
            falhasAnotadas[sbn.key] = agora
        }
        val chave = Texto.chaveContato(sbn.packageName, nome)
        val aviso = when {
            res != Resultado.RECUSADA -> Aviso.NAO_SE_APLICA
            !cfg.avisoLigado || cfg.mensagem.isBlank() -> Aviso.DESATIVADO
            LimiteAviso.avisadoRecente(Repo.estado(chave), agora) -> Aviso.JA_AVISADO
            else -> Aviso.AGUARDANDO
        }
        if (res == Resultado.RECUSADA) Repo.marcarRecusa(chave, agora)
        Repo.registrar(Registro(pacote = sbn.packageName, contato = nome, quando = agora, video = video,
            resultado = res, detalhe = detalhe, aviso = aviso))

        if (aviso == Aviso.AGUARDANDO) responderMensagemJaAberta(sbn.packageName, nome, cfg)
    }

    /** Recusa pelo EXTRA_DECLINE_INTENT; senão pelo botão "Recusar". Nunca toca em "Atender". */
    private fun recusar(n: Notification): Pair<Resultado, String> {
        val e = n.extras ?: Bundle()
        val decline = Extrator.parcelable<PendingIntent>(e, Extrator.EXTRA_DECLINE_INTENT)
        if (decline != null) {
            return try {
                enviar(decline, null)
                Resultado.RECUSADA to "pelo declineIntent"
            } catch (ex: Exception) {
                Resultado.FALHOU to "declineIntent: ${ex.javaClass.simpleName}"
            }
        }
        val acoes = n.actions.orEmpty()
        val idx = Detector.indiceRecusar(Extrator.extrairAcoes(n))
        if (idx < 0) return Resultado.SEM_BOTAO to "sem declineIntent nem botão Recusar"
        val acao = acoes[idx]
        if (Detector.ehAtender(acao.title?.toString())) return Resultado.SEM_BOTAO to "botão inseguro" // trava extra
        return try {
            enviar(acao.actionIntent, null)
            Resultado.RECUSADA to "pelo botão \"${acao.title}\""
        } catch (ex: Exception) {
            Resultado.FALHOU to "botão: ${ex.javaClass.simpleName}"
        }
    }

    // ------------------------------------------------------------------ mensagens

    private fun responderMensagemJaAberta(pacote: String, nome: String, cfg: Config) {
        val ativas = try { activeNotifications } catch (_: Exception) { null } ?: return
        for (sbn in ativas) {
            if (sbn.packageName != pacote) continue
            val info = Extrator.extrair(sbn)
            if (Detector.classificar(info) != Tipo.MENSAGEM) continue
            if (!Texto.mesmoContato(Detector.nomeContato(info), nome)) continue
            tratarMensagem(sbn, info, cfg)
            return
        }
    }

    private fun tratarMensagem(sbn: StatusBarNotification, info: InfoNotificacao, cfg: Config) {
        if (!cfg.ligado || !cfg.avisoLigado || cfg.mensagem.isBlank()) return
        if (!AvaliadorRegras.appEscolhido(cfg.regras, sbn.packageName)) return
        val nome = Detector.nomeContato(info)
        if (nome.isBlank()) return
        val chave = Texto.chaveContato(sbn.packageName, nome)
        val agora = System.currentTimeMillis()
        val estado = Repo.estado(chave)
        if (!LimiteAviso.podeAvisar(estado, agora)) return

        val idx = Detector.indiceResponder(info.acoes)
        val acao = sbn.notification.actions?.getOrNull(idx) ?: return
        val entradas = acao.remoteInputs?.takeIf { it.isNotEmpty() } ?: return

        Repo.marcarAviso(chave, agora) // marca antes de enviar: a resposta gera nova notificação
        try {
            val intent = Intent()
            val dados = Bundle()
            entradas.forEach { dados.putCharSequence(it.resultKey, cfg.mensagem) }
            RemoteInput.addResultsToIntent(entradas, intent, dados)
            RemoteInput.setResultsSource(intent, RemoteInput.SOURCE_FREE_FORM_INPUT)
            enviar(acao.actionIntent, intent)
            Repo.atualizarAvisoPendente(chave, Aviso.ENVIADO, agora)
            Diagnostico.evento(this, "aviso enviado (contato ${chave.hashCode()})")
        } catch (e: Exception) {
            Repo.desfazerAviso(chave, estado.ultimoAviso)
            Repo.atualizarAvisoPendente(chave, Aviso.FALHOU, agora)
            Diagnostico.evento(this, "ERRO ao enviar aviso: ${e.javaClass.simpleName}")
        }
    }

    private fun enviar(pi: PendingIntent, dados: Intent?) {
        val opcoes = if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
        } else null
        pi.send(this, 0, dados, null, null, null, opcoes)
    }
}
