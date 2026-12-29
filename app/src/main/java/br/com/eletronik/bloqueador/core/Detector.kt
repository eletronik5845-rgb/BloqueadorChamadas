package br.com.eletronik.bloqueador.core

/** Ação de uma notificação, já sem os objetos do Android. */
data class Acao(
    val titulo: String,
    val temRemoteInput: Boolean,
    val acaoSemantica: Int = 0,
    val contextual: Boolean = false,
)

/** Retrato de uma notificação com só o que a detecção precisa. */
data class InfoNotificacao(
    val pacote: String,
    val categoria: String? = null,
    val titulo: String? = null,
    val pessoaChamada: String? = null,
    val tipoChamada: Int? = null,
    val temDeclineIntent: Boolean = false,
    val temAnswerIntent: Boolean = false,
    val temHangUpIntent: Boolean = false,
    val emAndamento: Boolean = false,
    val resumoDeGrupo: Boolean = false,
    val conversaEmGrupo: Boolean = false,
    val tituloConversa: String? = null,
    val ultimaMensagemMinha: Boolean = false,
    val cronometro: Boolean = false,
    val pareceChamadaPerdida: Boolean = false,
    val acoes: List<Acao> = emptyList(),
)

enum class Tipo { CHAMADA_RECEBIDA, OUTRA_CHAMADA, MENSAGEM, MENSAGEM_GRUPO, OUTRA }

object Detector {
    val PACOTES = setOf("com.whatsapp", "com.whatsapp.w4b")

    const val CATEGORIA_CHAMADA = "call"            // Notification.CATEGORY_CALL
    const val CATEGORIA_CHAMADA_PERDIDA = "missed_call" // Notification.CATEGORY_MISSED_CALL
    const val TIPO_RECEBIDA = 1                     // CallStyle.CALL_TYPE_INCOMING
    const val TIPO_EM_ANDAMENTO = 2                 // CallStyle.CALL_TYPE_ONGOING
    const val TIPO_TRIAGEM = 3                      // CallStyle.CALL_TYPE_SCREENING
    const val SEMANTICA_RESPONDER = 1               // Notification.Action.SEMANTIC_ACTION_REPLY

    private val palavrasAtender = listOf("atender", "answer", "aceitar", "accept")
    private val palavrasRecusar = listOf("recusar", "decline", "rejeitar", "reject")
    private val exatasRecusar = setOf("recusar", "decline", "rejeitar", "reject")
    private val palavrasRetornar = listOf("retornar", "ligar de volta", "call back", "callback")

    fun ehAtender(titulo: String?): Boolean {
        val t = Texto.normalizar(titulo)
        return t.isNotEmpty() && palavrasAtender.any { t.contains(it) }
    }

    /** "Recusar"/"Decline", nunca algo que também pareça "Atender". */
    fun ehRecusar(titulo: String?): Boolean {
        val t = Texto.normalizar(titulo)
        return t.isNotEmpty() && !ehAtender(t) && palavrasRecusar.any { t.contains(it) }
    }

    /** Índice da ação "Recusar" (exata primeiro), ou -1. Nunca devolve "Atender". */
    fun indiceRecusar(acoes: List<Acao>): Int {
        val exata = acoes.indexOfFirst { !it.contextual && Texto.normalizar(it.titulo) in exatasRecusar }
        if (exata >= 0) return exata
        return acoes.indexOfFirst { !it.contextual && ehRecusar(it.titulo) }
    }

    /** Índice da ação de resposta com campo de texto (prefere a marcada como "Responder"). */
    fun indiceResponder(acoes: List<Acao>): Int {
        val semantica = acoes.indexOfFirst { it.temRemoteInput && it.acaoSemantica == SEMANTICA_RESPONDER }
        if (semantica >= 0) return semantica
        return acoes.indexOfFirst { it.temRemoteInput && !it.contextual }
    }

    fun ehChamadaRecebida(n: InfoNotificacao): Boolean {
        if (n.categoria != CATEGORIA_CHAMADA) return false
        when (n.tipoChamada) {
            TIPO_RECEBIDA -> return true
            TIPO_EM_ANDAMENTO, TIPO_TRIAGEM -> return false
        }
        if (n.cronometro) return false                       // chamada em curso mostra o tempo
        if (n.temHangUpIntent && !n.temAnswerIntent) return false // em andamento ou efetuada
        val temAtender = n.temAnswerIntent || n.acoes.any { !it.contextual && ehAtender(it.titulo) }
        val temRecusar = n.temDeclineIntent || n.acoes.any { !it.contextual && ehRecusar(it.titulo) }
        return temAtender && temRecusar
    }

    fun ehGrupo(n: InfoNotificacao): Boolean {
        if (n.conversaEmGrupo) return true
        val conversa = Texto.normalizar(n.tituloConversa)
        return conversa.isNotEmpty() && conversa != Texto.normalizar(Texto.nomeContato(n.titulo))
    }

    fun classificar(n: InfoNotificacao): Tipo {
        if (n.pacote !in PACOTES) return Tipo.OUTRA
        if (n.categoria == CATEGORIA_CHAMADA) {
            return if (ehChamadaRecebida(n)) Tipo.CHAMADA_RECEBIDA else Tipo.OUTRA_CHAMADA
        }
        if (n.categoria == CATEGORIA_CHAMADA_PERDIDA || n.pareceChamadaPerdida) return Tipo.OUTRA_CHAMADA
        if (n.acoes.any { ehRetornar(it.titulo) }) return Tipo.OUTRA_CHAMADA
        if (n.resumoDeGrupo) return Tipo.OUTRA
        if (n.ultimaMensagemMinha) return Tipo.OUTRA
        if (indiceResponder(n.acoes) < 0) return Tipo.OUTRA
        return if (ehGrupo(n)) Tipo.MENSAGEM_GRUPO else Tipo.MENSAGEM
    }

    /** Nome exibido do contato (na chamada, a pessoa do CallStyle tem prioridade). */
    fun nomeContato(n: InfoNotificacao): String {
        val pessoa = Texto.nomeContato(n.pessoaChamada)
        return pessoa.ifEmpty { Texto.nomeContato(n.titulo) }
    }

    private fun ehRetornar(titulo: String?): Boolean {
        val t = Texto.normalizar(titulo)
        return t.isNotEmpty() && palavrasRetornar.any { t.contains(it) }
    }
}
