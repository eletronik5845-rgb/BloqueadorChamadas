package br.com.eletronik.bloqueador.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import br.com.eletronik.bloqueador.data.MENSAGEM_PADRAO
import br.com.eletronik.bloqueador.data.Repo

@Composable
fun TelaMensagem(modifier: Modifier) {
    val cfg by Repo.config.collectAsState()
    var texto by rememberSaveable { mutableStateOf(cfg.mensagem) }
    val alterado = texto != cfg.mensagem

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Cartao {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Enviar aviso por texto", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (cfg.avisoLigado) "Ligado" else "Desligado: só recusa, sem responder.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = cfg.avisoLigado, onCheckedChange = { v -> Repo.atualizar { it.copy(avisoLigado = v) } })
            }
        }

        Cartao("Texto do aviso") {
            OutlinedTextField(
                value = texto, onValueChange = { texto = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                supportingText = { Text("${texto.length} caracteres") },
                isError = texto.isBlank(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { Repo.atualizar { it.copy(mensagem = texto.trim()) }; texto = texto.trim() },
                    enabled = alterado && texto.isNotBlank(),
                ) { Text(if (alterado) "Salvar" else "Salvo") }
                OutlinedButton(onClick = { texto = MENSAGEM_PADRAO }, enabled = texto != MENSAGEM_PADRAO) {
                    Text("Restaurar padrão")
                }
            }
        }

        Cartao("Como o aviso funciona") {
            Text("• Só vai para quem teve chamada recusada nas últimas 12 horas.", style = MaterialTheme.typography.bodyMedium)
            Text("• É enviado quando a pessoa manda uma mensagem (ou na hora, se já houver mensagem dela na tela).",
                style = MaterialTheme.typography.bodyMedium)
            Text("• No máximo 1 aviso por contato a cada 12 horas.", style = MaterialTheme.typography.bodyMedium)
            Text("• Nunca responde em grupos.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
