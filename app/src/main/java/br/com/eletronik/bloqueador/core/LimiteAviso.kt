package br.com.eletronik.bloqueador.core

/** Momentos (ms) da última chamada recusada e do último aviso enviado a um contato. */
data class EstadoContato(val ultimaRecusa: Long? = null, val ultimoAviso: Long? = null)

object LimiteAviso {
    const val JANELA_MS = 12L * 60 * 60 * 1000

    /** Teve chamada recusada nas últimas 12 h? */
    fun recusaRecente(estado: EstadoContato, agora: Long): Boolean {
        val r = estado.ultimaRecusa ?: return false
        return agora - r in 0..JANELA_MS
    }

    /** Já recebeu aviso nas últimas 12 h? (relógio voltando para trás também bloqueia) */
    fun avisadoRecente(estado: EstadoContato, agora: Long): Boolean {
        val a = estado.ultimoAviso ?: return false
        return agora - a < JANELA_MS
    }

    fun podeAvisar(estado: EstadoContato, agora: Long): Boolean =
        recusaRecente(estado, agora) && !avisadoRecente(estado, agora)
}
