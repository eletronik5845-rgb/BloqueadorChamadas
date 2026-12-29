package br.com.eletronik.bloqueador.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.StatusBarNotification
import br.com.eletronik.bloqueador.core.Acao
import br.com.eletronik.bloqueador.core.InfoNotificacao
import br.com.eletronik.bloqueador.core.Texto

/** Converte a notificação do Android no retrato usado pelo [br.com.eletronik.bloqueador.core.Detector]. */
object Extrator {
    // Constantes do Notification.CallStyle (API 31), escritas à mão porque o minSdk é 29.
    const val EXTRA_CALL_TYPE = "android.callType"
    const val EXTRA_CALL_PERSON = "android.callPerson"
    const val EXTRA_DECLINE_INTENT = "android.declineIntent"
    const val EXTRA_ANSWER_INTENT = "android.answerIntent"
    const val EXTRA_HANG_UP_INTENT = "android.hangUpIntent"

    fun extrair(sbn: StatusBarNotification): InfoNotificacao {
        val n = sbn.notification
        val e = n.extras ?: Bundle()
        val texto = Texto.normalizar(e.getCharSequence(Notification.EXTRA_TEXT)?.toString())
        return InfoNotificacao(
            pacote = sbn.packageName,
            categoria = n.category,
            titulo = e.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            pessoaChamada = parcelable<Person>(e, EXTRA_CALL_PERSON)?.name?.toString(),
            tipoChamada = if (e.containsKey(EXTRA_CALL_TYPE)) e.getInt(EXTRA_CALL_TYPE) else null,
            temDeclineIntent = parcelable<PendingIntent>(e, EXTRA_DECLINE_INTENT) != null,
            temAnswerIntent = parcelable<PendingIntent>(e, EXTRA_ANSWER_INTENT) != null,
            temHangUpIntent = parcelable<PendingIntent>(e, EXTRA_HANG_UP_INTENT) != null,
            emAndamento = n.flags and Notification.FLAG_ONGOING_EVENT != 0,
            resumoDeGrupo = n.flags and Notification.FLAG_GROUP_SUMMARY != 0,
            conversaEmGrupo = e.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false),
            tituloConversa = e.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString(),
            ultimaMensagemMinha = ultimaMensagemMinha(e),
            cronometro = e.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false),
            // Só olha o texto quando não é conversa: um cliente pode escrever "vi sua chamada perdida".
            pareceChamadaPerdida = !temMensagens(e) && ((texto.contains("chamada") && texto.contains("perdida")) ||
                texto.contains("missed call") || texto.contains("missed voice call") || texto.contains("missed video call")),
            acoes = extrairAcoes(n),
        )
    }

    fun extrairAcoes(n: Notification): List<Acao> = n.actions.orEmpty().map { a ->
        Acao(
            titulo = a.title?.toString().orEmpty(),
            temRemoteInput = a.remoteInputs?.any { it.allowFreeFormInput } == true,
            acaoSemantica = a.semanticAction,
            contextual = a.isContextual,
        )
    }

    /** Usado só para o histórico (voz ou vídeo); o texto não é guardado. */
    fun ehVideo(sbn: StatusBarNotification): Boolean {
        val e = sbn.notification.extras ?: return false
        val t = Texto.normalizar(e.getCharSequence(Notification.EXTRA_TEXT)?.toString()) + " " +
            Texto.normalizar(sbn.notification.channelId)
        return t.contains("video")
    }

    /** No MessagingStyle, mensagem sem remetente é do próprio usuário do aparelho. */
    private fun ultimaMensagemMinha(e: Bundle): Boolean {
        @Suppress("DEPRECATION")
        val msgs: Array<Parcelable> = e.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return false
        val ultima = msgs.lastOrNull() as? Bundle ?: return false
        val remetente = ultima.getCharSequence("sender")
        val pessoa = parcelable<Person>(ultima, "sender_person")
        if (remetente == null && pessoa == null) return true
        // Alguns apps põem o próprio usuário como remetente: compara com android.messagingUser.
        val eu = parcelable<Person>(e, "android.messagingUser") ?: return false
        if (eu.key != null && pessoa?.key != null) return eu.key == pessoa.key
        val nomeEu = Texto.normalizar(eu.name?.toString())
        val nomeRem = Texto.normalizar((pessoa?.name ?: remetente)?.toString())
        return nomeEu.isNotEmpty() && nomeEu == nomeRem
    }

    @Suppress("DEPRECATION")
    private fun temMensagens(e: Bundle): Boolean =
        try { !e.getParcelableArray(Notification.EXTRA_MESSAGES).isNullOrEmpty() } catch (_: Exception) { false }

    @Suppress("DEPRECATION")
    inline fun <reified T : Parcelable> parcelable(b: Bundle, chave: String): T? =
        try { b.getParcelable<Parcelable>(chave) as? T } catch (_: Exception) { null }
}
