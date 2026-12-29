package br.com.eletronik.bloqueador.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectorTest {
    private val wa = "com.whatsapp"
    private val business = "com.whatsapp.w4b"
    private val recusar = Acao("Recusar", false)
    private val atender = Acao("Atender", false)

    private fun chamada(
        acoes: List<Acao> = listOf(recusar, atender),
        pacote: String = wa,
        categoria: String? = "call",
        tipo: Int? = null,
        cronometro: Boolean = false,
        hangUp: Boolean = false,
    ) = InfoNotificacao(
        pacote = pacote, categoria = categoria, titulo = "Maria", tipoChamada = tipo,
        cronometro = cronometro, temHangUpIntent = hangUp, emAndamento = true, acoes = acoes,
    )

    private fun mensagem(titulo: String = "Maria", grupo: Boolean = false, conversa: String? = null) =
        InfoNotificacao(
            pacote = wa, categoria = "msg", titulo = titulo, conversaEmGrupo = grupo, tituloConversa = conversa,
            acoes = listOf(Acao("Responder", true, 1), Acao("Marcar como lida", false, 2)),
        )

    @Test fun chamadaRecebidaPelosBotoes() =
        assertEquals(Tipo.CHAMADA_RECEBIDA, Detector.classificar(chamada()))

    @Test fun chamadaRecebidaNoBusinessEmIngles() =
        assertEquals(Tipo.CHAMADA_RECEBIDA,
            Detector.classificar(chamada(listOf(Acao("Decline", false), Acao("Answer", false)), pacote = business)))

    @Test fun chamadaRecebidaPeloCallStyleMesmoSemBotoes() =
        assertEquals(Tipo.CHAMADA_RECEBIDA, Detector.classificar(chamada(emptyList(), tipo = 1)))

    @Test fun chamadaRecebidaPelosIntentsDoCallStyle() {
        val n = chamada(emptyList()).copy(temDeclineIntent = true, temAnswerIntent = true)
        assertEquals(Tipo.CHAMADA_RECEBIDA, Detector.classificar(n))
    }

    @Test fun chamadaEmAndamentoNaoERecebida() {
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(chamada(listOf(Acao("Desligar", false)), tipo = 2)))
        assertEquals(Tipo.OUTRA_CHAMADA,
            Detector.classificar(chamada(listOf(Acao("Desligar", false), Acao("Mudo", false)), cronometro = true)))
        // mesmo que algum botão pareça "Recusar", o tipo "em andamento" manda
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(chamada(tipo = 2)))
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(chamada(cronometro = true)))
    }

    @Test fun chamadaEfetuadaNaoERecebida() {
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(chamada(listOf(Acao("Desligar", false)))))
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(chamada(listOf(Acao("Hang up", false)), hangUp = true)))
    }

    @Test fun chamadaEmTriagemNaoERecebida() =
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(chamada(tipo = 3)))

    @Test fun chamadaPerdidaNaoERecebida() {
        val perdida = InfoNotificacao(pacote = wa, categoria = "missed_call", titulo = "Maria",
            acoes = listOf(Acao("Retornar chamada", false), Acao("Responder", true, 1)))
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(perdida))
        val semCategoria = perdida.copy(categoria = null)
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(semCategoria))
        val pelaFrase = InfoNotificacao(pacote = wa, titulo = "Maria", pareceChamadaPerdida = true,
            acoes = listOf(Acao("Responder", true, 1)))
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(pelaFrase))
    }

    @Test fun exigeCategoriaDeChamada() =
        assertEquals(Tipo.OUTRA, Detector.classificar(chamada(categoria = null)))

    @Test fun ignoraOutrosApps() =
        assertEquals(Tipo.OUTRA, Detector.classificar(chamada(pacote = "com.android.dialer")))

    @Test fun chamadaSoComAtenderNaoERecebidaPelosBotoes() =
        assertEquals(Tipo.OUTRA_CHAMADA, Detector.classificar(chamada(listOf(atender))))

    @Test fun recusarNuncaEscolheAtender() {
        assertEquals(0, Detector.indiceRecusar(listOf(recusar, atender)))
        assertEquals(1, Detector.indiceRecusar(listOf(atender, recusar)))
        assertEquals(-1, Detector.indiceRecusar(listOf(atender)))
        assertEquals(-1, Detector.indiceRecusar(listOf(Acao("Recusar e atender", false))))
        assertFalse(Detector.ehRecusar("Atender"))
        assertFalse(Detector.ehRecusar("Answer"))
        assertTrue(Detector.ehRecusar("RECUSAR"))
        // a exata tem prioridade sobre variações
        assertEquals(1, Detector.indiceRecusar(listOf(Acao("Recusar com mensagem", false), recusar)))
    }

    @Test fun recusarIgnoraSugestoesContextuais() =
        assertEquals(-1, Detector.indiceRecusar(listOf(Acao("Recusar", false, contextual = true), atender)))

    @Test fun mensagemIndividual() =
        assertEquals(Tipo.MENSAGEM, Detector.classificar(mensagem()))

    @Test fun mensagemComTituloDeConversaIgualAoContato() =
        assertEquals(Tipo.MENSAGEM, Detector.classificar(mensagem(conversa = "Maria")))

    @Test fun mensagemDeGrupo() {
        assertEquals(Tipo.MENSAGEM_GRUPO, Detector.classificar(mensagem(grupo = true)))
        assertEquals(Tipo.MENSAGEM_GRUPO, Detector.classificar(mensagem(titulo = "Maria", conversa = "Família")))
    }

    @Test fun resumoEMensagemMinhaNaoContam() {
        assertEquals(Tipo.OUTRA, Detector.classificar(mensagem().copy(resumoDeGrupo = true)))
        assertEquals(Tipo.OUTRA, Detector.classificar(mensagem().copy(ultimaMensagemMinha = true)))
    }

    @Test fun mensagemSemCampoDeRespostaNaoConta() =
        assertEquals(Tipo.OUTRA, Detector.classificar(mensagem().copy(acoes = listOf(Acao("Marcar como lida", false)))))

    @Test fun preferenciaPelaAcaoResponder() {
        val acoes = listOf(Acao("Sugestão", true, 0, contextual = true), Acao("Responder", true, 1))
        assertEquals(1, Detector.indiceResponder(acoes))
    }

    @Test fun nomeDoContato() {
        assertEquals("Maria", Detector.nomeContato(mensagem(titulo = "Maria (3 mensagens)")))
        assertEquals("João", Detector.nomeContato(mensagem(titulo = "João (2 new messages)")))
        assertEquals("+55 54 99999-0000", Detector.nomeContato(mensagem(titulo = "\u202A+55 54 99999-0000\u202C")))
        val callStyle = chamada().copy(pessoaChamada = "Maria Silva", titulo = "Chamada de voz")
        assertEquals("Maria Silva", Detector.nomeContato(callStyle))
    }
}
