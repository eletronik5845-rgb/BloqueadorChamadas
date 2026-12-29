package br.com.eletronik.bloqueador.core

import java.time.DayOfWeek
import java.time.LocalDateTime

/**
 * Faixa de horário em minutos do dia. Fim menor que início = passa da meia-noite
 * (vale para o dia em que começa). Início igual ao fim = o dia inteiro.
 */
data class Intervalo(
    val dias: Set<DayOfWeek>,
    val inicioMin: Int,
    val fimMin: Int,
)

data class Regras(
    val recusarTodas: Boolean = true,
    val intervalos: List<Intervalo> = emptyList(),
    val liberados: List<String> = emptyList(),
    /** Quais WhatsApp o bloqueador vigia (normal e/ou Business). */
    val apps: Set<String> = Detector.PACOTES,
)

enum class Decisao { DESLIGADO, LIBERADO, FORA_DO_HORARIO, RECUSAR }

object AvaliadorRegras {

    fun intervaloAtivo(i: Intervalo, agora: LocalDateTime): Boolean {
        val min = agora.hour * 60 + agora.minute
        val dia = agora.dayOfWeek
        return when {
            i.inicioMin == i.fimMin -> dia in i.dias
            i.inicioMin < i.fimMin -> dia in i.dias && min >= i.inicioMin && min < i.fimMin
            else -> (dia in i.dias && min >= i.inicioMin) || (dia.minus(1) in i.dias && min < i.fimMin)
        }
    }

    fun dentroDoHorario(regras: Regras, agora: LocalDateTime): Boolean {
        if (regras.recusarTodas) return true
        return regras.intervalos.any { intervaloAtivo(it, agora) }
    }

    fun contatoLiberado(regras: Regras, nome: String?): Boolean {
        return regras.liberados.any { Texto.mesmoContato(it, nome) }
    }

    fun appEscolhido(regras: Regras, pacote: String?): Boolean = pacote == null || pacote in regras.apps

    fun decidirChamada(
        ligado: Boolean, regras: Regras, nome: String?, agora: LocalDateTime, pacote: String? = null,
    ): Decisao = when {
        !ligado || !appEscolhido(regras, pacote) -> Decisao.DESLIGADO
        contatoLiberado(regras, nome) -> Decisao.LIBERADO
        !dentroDoHorario(regras, agora) -> Decisao.FORA_DO_HORARIO
        else -> Decisao.RECUSAR
    }
}
