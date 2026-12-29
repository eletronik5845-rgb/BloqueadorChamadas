package br.com.eletronik.bloqueador.core

import java.text.Normalizer

/** Normalização de nomes e rótulos (sem acento, minúsculas, sem marcas invisíveis). */
object Texto {
    private val marcas = Regex("\\p{Mn}+")
    private val invisiveis = Regex("\\p{Cf}+") // marcas de direção que o WhatsApp põe em números
    private val espacos = Regex("\\s+")
    private val sufixoContagem = Regex(
        """\s*\(\s*\d+\s+(novas?\s+)?(mensagens?|messages?|new messages?)\s*\)\s*$""",
        RegexOption.IGNORE_CASE
    )

    fun normalizar(s: String?): String {
        if (s.isNullOrEmpty()) return ""
        val semAcento = Normalizer.normalize(s, Normalizer.Form.NFD).replace(marcas, "")
        return semAcento.replace(invisiveis, "").lowercase().replace(espacos, " ").trim()
    }

    /** Nome exibido na notificação, sem "(3 mensagens)" e sem caracteres invisíveis. */
    fun nomeContato(titulo: String?): String {
        if (titulo.isNullOrBlank()) return ""
        return titulo.replace(invisiveis, "").replace(sufixoContagem, "").replace(espacos, " ").trim()
    }

    private val pareceTelefone = Regex("""^[+\d\s().\-]+$""")

    /**
     * Identidade do contato para comparar nomes: sem acento e minúsculas; se for um número de
     * telefone, só os dígitos ("+55 54 99999-1234" = "5554999991234"). Sem DDI, compara o final.
     */
    fun identidade(nome: String?): String {
        val n = normalizar(nomeContato(nome))
        if (n.isNotEmpty() && pareceTelefone.matches(n)) {
            val digitos = n.filter { it.isDigit() }
            if (digitos.length >= 8) return "#" + digitos.takeLast(11)
        }
        return n
    }

    fun mesmoContato(a: String?, b: String?): Boolean {
        val x = identidade(a)
        return x.isNotEmpty() && x == identidade(b)
    }

    /** Chave do contato: app + identidade (WhatsApp e Business são contas diferentes). */
    fun chaveContato(pacote: String, nome: String): String = pacote + "|" + identidade(nome)
}
