package br.com.eletronik.bloqueador.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.eletronik.bloqueador.core.LimiteAviso
import br.com.eletronik.bloqueador.data.Aviso
import br.com.eletronik.bloqueador.data.Registro
import br.com.eletronik.bloqueador.data.Repo
import br.com.eletronik.bloqueador.data.Resultado
import br.com.eletronik.bloqueador.service.BloqueadorService
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val fData = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val fHora = DateTimeFormatter.ofPattern("HH:mm")
private fun quando(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())

@Composable
fun TelaHistorico(modifier: Modifier) {
    val lista by Repo.historico.collectAsState()
    var confirmar by remember { mutableStateOf(false) }

    if (lista.isEmpty()) {
        Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Nenhuma chamada registrada ainda.", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${lista.size} registro(s)", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { confirmar = true }) { Text("Limpar") }
            }
        }
        items(lista, key = { it.id }) { ItemHistorico(it) }
    }
    if (confirmar) {
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text("Limpar histórico?") },
            text = { Text("Os registros serão apagados. O limite de 1 aviso a cada 12 h continua valendo.") },
            confirmButton = { TextButton(onClick = { Repo.limparHistorico(); confirmar = false }) { Text("Limpar") } },
            dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun ItemHistorico(r: Registro) {
    val z = quando(r.quando)
    val (resultado, corResultado) = textoResultado(r)
    val aviso = textoAviso(r)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row {
                Text(r.contato.ifBlank { "(sem nome)" }, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text("${z.format(fData)}  ${z.format(fHora)}", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                (if (r.pacote == "com.whatsapp.w4b") "WhatsApp Business" else "WhatsApp") +
                    " · chamada de " + (if (r.video) "vídeo" else "voz"),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(resultado, color = corResultado, style = MaterialTheme.typography.bodyMedium)
            if (aviso != null) Text(aviso, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun textoResultado(r: Registro): Pair<String, Color> = when (r.resultado) {
    Resultado.RECUSADA -> "Recusada" to VerdeOk
    Resultado.SEM_BOTAO -> (if (r.detalhe == BloqueadorService.ESCONDIDA)
        "Não recusada: o Android escondeu a chamada (veja \"Números não salvos\" no Início)"
    else "Não recusada: botão Recusar não encontrado") to VermelhoAlerta
    Resultado.FALHOU -> "Falha ao recusar (${r.detalhe ?: "erro"})" to VermelhoAlerta
    Resultado.LIBERADO -> "Não recusada: contato liberado" to MaterialTheme.colorScheme.onSurfaceVariant
    Resultado.FORA_DO_HORARIO -> "Não recusada: fora do horário" to MaterialTheme.colorScheme.onSurfaceVariant
}

private fun textoAviso(r: Registro): String? = when (r.aviso) {
    Aviso.ENVIADO -> {
        val a = r.avisoQuando?.let { quando(it) }
        if (a == null) "Aviso enviado"
        else if (a.toLocalDate() == quando(r.quando).toLocalDate()) "Aviso enviado às ${a.format(fHora)}"
        else "Aviso enviado em ${a.format(fData)} às ${a.format(fHora)}"
    }
    Aviso.AGUARDANDO ->
        if (System.currentTimeMillis() - r.quando <= LimiteAviso.JANELA_MS) "Aviso: aguardando mensagem do contato"
        else "Aviso não enviado (contato não escreveu em 12 h)"
    Aviso.JA_AVISADO -> "Aviso não enviado (já avisado nas últimas 12 h)"
    Aviso.DESATIVADO -> "Aviso não enviado (aviso desligado)"
    Aviso.FALHOU -> "Falha ao enviar o aviso"
    Aviso.NAO_SE_APLICA -> null
}
