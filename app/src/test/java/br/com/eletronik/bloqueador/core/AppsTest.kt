package br.com.eletronik.bloqueador.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class AppsTest {
    private val agora = LocalDateTime.of(2026, 12, 28, 10, 0)
    private val wa = "com.whatsapp"
    private val biz = "com.whatsapp.w4b"

    @Test fun padraoBloqueiaOsDois() {
        val r = Regras()
        assertEquals(Decisao.RECUSAR, AvaliadorRegras.decidirChamada(true, r, "Ana", agora, wa))
        assertEquals(Decisao.RECUSAR, AvaliadorRegras.decidirChamada(true, r, "Ana", agora, biz))
    }

    @Test fun soBusiness() {
        val r = Regras(apps = setOf(biz))
        assertEquals(Decisao.DESLIGADO, AvaliadorRegras.decidirChamada(true, r, "Ana", agora, wa))
        assertEquals(Decisao.RECUSAR, AvaliadorRegras.decidirChamada(true, r, "Ana", agora, biz))
    }

    @Test fun soNormal() {
        val r = Regras(apps = setOf(wa))
        assertEquals(Decisao.RECUSAR, AvaliadorRegras.decidirChamada(true, r, "Ana", agora, wa))
        assertEquals(Decisao.DESLIGADO, AvaliadorRegras.decidirChamada(true, r, "Ana", agora, biz))
    }

    @Test fun nenhumMarcadoNaoRecusaNada() {
        val r = Regras(apps = emptySet())
        assertEquals(Decisao.DESLIGADO, AvaliadorRegras.decidirChamada(true, r, "Ana", agora, wa))
        assertEquals(Decisao.DESLIGADO, AvaliadorRegras.decidirChamada(true, r, "Ana", agora, biz))
    }
}
