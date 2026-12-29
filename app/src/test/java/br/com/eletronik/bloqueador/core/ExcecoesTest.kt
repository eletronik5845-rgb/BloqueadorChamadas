package br.com.eletronik.bloqueador.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ExcecoesTest {
    private val agora = LocalDateTime.of(2026, 12, 28, 10, 0)
    private val regras = Regras(liberados = listOf("Mãe", "  José da Silva ", "+55 54 99999-0000"))

    @Test fun liberadoIgnoraAcentoMaiusculaEEspacos() {
        assertTrue(AvaliadorRegras.contatoLiberado(regras, "mae"))
        assertTrue(AvaliadorRegras.contatoLiberado(regras, "MÃE"))
        assertTrue(AvaliadorRegras.contatoLiberado(regras, "jose  da   silva"))
        assertTrue(AvaliadorRegras.contatoLiberado(regras, "Mãe (2 mensagens)"))
        assertTrue(AvaliadorRegras.contatoLiberado(regras, "\u202A+55 54 99999-0000\u202C"))
    }

    @Test fun naoLiberaNomeParecido() {
        assertFalse(AvaliadorRegras.contatoLiberado(regras, "Mãe Joana"))
        assertFalse(AvaliadorRegras.contatoLiberado(regras, "José"))
        assertFalse(AvaliadorRegras.contatoLiberado(regras, ""))
        assertFalse(AvaliadorRegras.contatoLiberado(regras, null))
    }

    @Test fun nomeVazioNaListaNaoLiberaDesconhecido() =
        assertFalse(AvaliadorRegras.contatoLiberado(Regras(liberados = listOf("", " ")), ""))

    @Test fun liberadoVenceAtePeloHorario() {
        assertEquals(Decisao.LIBERADO, AvaliadorRegras.decidirChamada(true, regras, "Mae", agora))
        assertEquals(Decisao.RECUSAR, AvaliadorRegras.decidirChamada(true, regras, "Cliente", agora))
    }
}
