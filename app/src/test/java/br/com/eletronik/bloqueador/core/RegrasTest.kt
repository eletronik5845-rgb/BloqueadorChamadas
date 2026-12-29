package br.com.eletronik.bloqueador.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.TUESDAY
import java.time.LocalDateTime

class RegrasTest {
    // 28/12/2026 é segunda-feira
    private fun seg(h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, 28, h, m)
    private fun ter(h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, 29, h, m)
    private fun dom(h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, 27, h, m)

    private val comercial = Intervalo(setOf(MONDAY, TUESDAY, FRIDAY), 8 * 60, 18 * 60)

    @Test fun recusarTodasVaiSempre() {
        val r = Regras(recusarTodas = true)
        assertTrue(AvaliadorRegras.dentroDoHorario(r, dom(3)))
        assertTrue(AvaliadorRegras.dentroDoHorario(r, seg(12)))
    }

    @Test fun soNoHorarioSemFaixasNuncaRecusa() =
        assertFalse(AvaliadorRegras.dentroDoHorario(Regras(recusarTodas = false), seg(12)))

    @Test fun dentroEForaDaFaixa() {
        val r = Regras(recusarTodas = false, intervalos = listOf(comercial))
        assertTrue(AvaliadorRegras.dentroDoHorario(r, seg(8, 0)))   // início conta
        assertTrue(AvaliadorRegras.dentroDoHorario(r, seg(17, 59)))
        assertFalse(AvaliadorRegras.dentroDoHorario(r, seg(18, 0))) // fim não conta
        assertFalse(AvaliadorRegras.dentroDoHorario(r, seg(7, 59)))
        assertFalse(AvaliadorRegras.dentroDoHorario(r, dom(12)))    // dia não marcado
    }

    @Test fun faixaQuePassaDaMeiaNoite() {
        val noite = Intervalo(setOf(MONDAY), 22 * 60, 6 * 60)
        val r = Regras(recusarTodas = false, intervalos = listOf(noite))
        assertTrue(AvaliadorRegras.dentroDoHorario(r, seg(23)))
        assertTrue(AvaliadorRegras.dentroDoHorario(r, ter(5, 59)))  // madrugada seguinte
        assertFalse(AvaliadorRegras.dentroDoHorario(r, ter(6, 0)))
        assertFalse(AvaliadorRegras.dentroDoHorario(r, seg(3)))     // madrugada de segunda é de domingo
        assertFalse(AvaliadorRegras.dentroDoHorario(r, ter(23)))
    }

    @Test fun domingoParaSegundaVoltaASemana() {
        val r = Regras(recusarTodas = false, intervalos = listOf(Intervalo(setOf(SUNDAY), 20 * 60, 2 * 60)))
        assertTrue(AvaliadorRegras.dentroDoHorario(r, seg(1)))
    }

    @Test fun inicioIgualAoFimEODiaInteiro() {
        val r = Regras(recusarTodas = false, intervalos = listOf(Intervalo(setOf(SUNDAY, SATURDAY), 0, 0)))
        assertTrue(AvaliadorRegras.dentroDoHorario(r, dom(0)))
        assertTrue(AvaliadorRegras.dentroDoHorario(r, dom(23, 59)))
        assertFalse(AvaliadorRegras.dentroDoHorario(r, seg(12)))
    }

    @Test fun variasFaixas() {
        val r = Regras(recusarTodas = false, intervalos = listOf(
            Intervalo(setOf(MONDAY), 8 * 60, 12 * 60),
            Intervalo(setOf(MONDAY), 13 * 60 + 30, 18 * 60),
        ))
        assertTrue(AvaliadorRegras.dentroDoHorario(r, seg(9)))
        assertFalse(AvaliadorRegras.dentroDoHorario(r, seg(13)))   // almoço
        assertTrue(AvaliadorRegras.dentroDoHorario(r, seg(14)))
    }

    @Test fun decisaoRespeitaOHorario() {
        val r = Regras(recusarTodas = false, intervalos = listOf(comercial))
        assertEquals(Decisao.RECUSAR, AvaliadorRegras.decidirChamada(true, r, "Maria", seg(10)))
        assertEquals(Decisao.FORA_DO_HORARIO, AvaliadorRegras.decidirChamada(true, r, "Maria", seg(20)))
        assertEquals(Decisao.DESLIGADO, AvaliadorRegras.decidirChamada(false, r, "Maria", seg(10)))
    }
}
