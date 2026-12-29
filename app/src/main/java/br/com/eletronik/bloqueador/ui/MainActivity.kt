package br.com.eletronik.bloqueador.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import br.com.eletronik.bloqueador.data.Repo

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(applicationContext)
        enableEdgeToEdge()
        setContent { Tema { App() } }
    }
}

private data class Aba(val titulo: String, val icone: ImageVector)

@Suppress("DEPRECATION")
private val abas = listOf(
    Aba("Início", Icons.Filled.Home),
    Aba("Regras", Icons.Filled.DateRange),
    Aba("Mensagem", Icons.Filled.Email),
    Aba("Histórico", Icons.Filled.List),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App() {
    var aba by rememberSaveable { mutableIntStateOf(0) }
    var diagnostico by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = diagnostico) { diagnostico = false }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(if (diagnostico) "Diagnóstico" else "Bloqueador de Chamadas") })
        },
        bottomBar = {
            NavigationBar {
                abas.forEachIndexed { i, a ->
                    NavigationBarItem(
                        selected = !diagnostico && aba == i,
                        onClick = { aba = i; diagnostico = false },
                        icon = { Icon(a.icone, contentDescription = null) },
                        label = { Text(a.titulo) },
                    )
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        if (diagnostico) {
            TelaDiagnostico(m)
        } else when (aba) {
            0 -> TelaInicio(m, abrirDiagnostico = { diagnostico = true })
            1 -> TelaRegras(m)
            2 -> TelaMensagem(m)
            else -> TelaHistorico(m)
        }
    }
}
