package br.com.eletronik.bloqueador.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LimiteAvisoTest {
    private val h = 60L * 60 * 1000
    private val agora = 1_000L * h

    @Test fun semRecusaNaoAvisa() =
        assertFalse(LimiteAviso.podeAvisar(EstadoContato(), agora))

    @Test fun recusaRecenteSemAvisoAvisa() =
        assertTrue(LimiteAviso.podeAvisar(EstadoContato(ultimaRecusa = agora - 1 * h), agora))

    @Test fun recusaDeExatas12hAindaVale() =
        assertTrue(LimiteAviso.podeAvisar(EstadoContato(ultimaRecusa = agora - 12 * h), agora))

    @Test fun recusaDeMaisDe12hNaoAvisa() =
        assertFalse(LimiteAviso.podeAvisar(EstadoContato(ultimaRecusa = agora - 12 * h - 1), agora))

    @Test fun avisoNasUltimas12hBloqueia() {
        assertFalse(LimiteAviso.podeAvisar(EstadoContato(agora - 1 * h, agora - 2 * h), agora))
        assertFalse(LimiteAviso.podeAvisar(EstadoContato(agora - 1 * h, agora - 12 * h + 1), agora))
    }

    @Test fun avisoDeExatas12hLiberaNovo() =
        assertTrue(LimiteAviso.podeAvisar(EstadoContato(agora - 1 * h, agora - 12 * h), agora))

    @Test fun relogioVoltandoNaoGeraAvisoDuplicado() {
        assertFalse(LimiteAviso.podeAvisar(EstadoContato(agora - h, agora + h), agora))
        assertFalse(LimiteAviso.podeAvisar(EstadoContato(ultimaRecusa = agora + h), agora))
    }

    @Test fun sequenciaDeUmDia() {
        var estado = EstadoContato(ultimaRecusa = agora)
        assertTrue(LimiteAviso.podeAvisar(estado, agora + h))
        estado = estado.copy(ultimoAviso = agora + h)                 // 1º aviso
        estado = estado.copy(ultimaRecusa = agora + 5 * h)            // ligou de novo
        assertFalse(LimiteAviso.podeAvisar(estado, agora + 6 * h))    // mesma janela
        estado = estado.copy(ultimaRecusa = agora + 14 * h)           // ligou no dia seguinte
        assertTrue(LimiteAviso.podeAvisar(estado, agora + 14 * h))
    }

    @Test fun whatsappEBusinessSaoContatosDiferentes() {
        assertNotEquals(Texto.chaveContato("com.whatsapp", "Maria"), Texto.chaveContato("com.whatsapp.w4b", "Maria"))
        assertEquals(Texto.chaveContato("com.whatsapp", "Maria"), Texto.chaveContato("com.whatsapp", " MARIA "))
    }
}
