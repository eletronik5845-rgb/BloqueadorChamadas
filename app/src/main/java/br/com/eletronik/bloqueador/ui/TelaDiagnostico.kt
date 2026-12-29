package br.com.eletronik.bloqueador.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import br.com.eletronik.bloqueador.data.Diagnostico
import br.com.eletronik.bloqueador.data.Repo

@Composable
fun TelaDiagnostico(modifier: Modifier) {
    val ctx = LocalContext.current
    val cfg by Repo.config.collectAsState()
    var versao by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { versao++ }
    val tamanho = remember(versao) { Diagnostico.tamanho(ctx) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Cartao {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Modo diagnóstico", fontWeight = FontWeight.SemiBold)
                    Text(if (cfg.diagnostico) "Registrando" else "Desligado", style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = cfg.diagnostico, onCheckedChange = { v ->
                    Repo.atualizar { it.copy(diagnostico = v) }
                    if (v) Diagnostico.evento(ctx, "diagnóstico ligado")
                })
            }
            Text(
                "Grava categoria, extras e botões de cada notificação do WhatsApp e do Business, e o que o app " +
                    "decidiu (chamada recebida, mensagem, grupo...). O texto das mensagens e os nomes NÃO são gravados.",
                style = MaterialTheme.typography.bodySmall,
            )
            Text("Para testar: ligue o diagnóstico, peça para alguém ligar e mandar uma mensagem, depois exporte.",
                style = MaterialTheme.typography.bodySmall)
        }

        Cartao("Arquivo") {
            Text("Tamanho atual: ${"%.1f".format(tamanho / 1024.0)} KB", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = {
                try {
                    val f = Diagnostico.copiaParaCompartilhar(ctx)
                    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.arquivos", f)
                    val envio = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .putExtra(Intent.EXTRA_SUBJECT, "Diagnóstico - Bloqueador de Chamadas")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(Intent.createChooser(envio, "Exportar diagnóstico"))
                } catch (e: Exception) {
                    Toast.makeText(ctx, "Não foi possível exportar: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Exportar (compartilhar)") }
            OutlinedButton(onClick = {
                val msg = try { "Salvo em Download: " + Diagnostico.salvarEmDownloads(ctx) }
                catch (e: Exception) { "Não foi possível salvar: ${e.message}" }
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            }, modifier = Modifier.fillMaxWidth()) { Text("Salvar na pasta Download") }
            TextButton(onClick = { Diagnostico.limpar(ctx); versao++ }) { Text("Apagar registro") }
        }
    }
}
