package br.com.eletronik.bloqueador.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextoTest {
    @Test fun numeroComESemDdiEhOMesmoContato() {
        assertTrue(Texto.mesmoContato("+55 54 99999-1234", "(54) 99999-1234"))
        assertTrue(Texto.mesmoContato("\u202A+55 54 99999-1234\u202C", "+5554999991234"))
    }

    @Test fun numerosDiferentesNaoSeMisturam() =
        assertFalse(Texto.mesmoContato("+55 54 99999-1234", "+55 54 99999-4321"))

    @Test fun nomeComNumeroNaoViraSoDigitos() =
        assertFalse(Texto.mesmoContato("Loja 2", "Loja 3"))

    @Test fun nomeComContagemDeMensagens() =
        assertTrue(Texto.mesmoContato("Maria (3 mensagens)", "maria"))

    @Test fun vazioNuncaCombina() {
        assertFalse(Texto.mesmoContato("", ""))
        assertFalse(Texto.mesmoContato(null, "Maria"))
    }

    @Test fun chaveIgualParaNumeroEscritoDeJeitoDiferente() =
        assertEquals(
            Texto.chaveContato("com.whatsapp", "+55 54 99999-1234"),
            Texto.chaveContato("com.whatsapp", "54 99999 1234"),
        )

    @Test fun whatsappEBusinessSaoContasDiferentes() =
        assertFalse(Texto.chaveContato("com.whatsapp", "Maria") == Texto.chaveContato("com.whatsapp.w4b", "Maria"))

    @Test fun liberadoPorNumero() {
        val r = Regras(liberados = listOf("(54) 99999-1234"))
        assertTrue(AvaliadorRegras.contatoLiberado(r, "+55 54 99999-1234"))
    }
}
