package com.lorenziinfo.lifeleveling.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.ui.LifeLevelingTheme
import com.lorenziinfo.lifeleveling.ui.Sys

/** Tela exigida pelo Health Connect explicando o uso dos dados. */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Game.ensureLoaded(this)
        setContent {
            LifeLevelingTheme {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Sys.Bg)
                        .padding(24.dp)
                ) {
                    Text("Privacidade dos dados de saúde", color = Sys.Blue, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "O Life Leveling lê do Health Connect apenas passos, calorias ativas e peso do dia, " +
                            "para mostrar seu progresso e dar XP. Esses dados ficam somente neste celular, " +
                            "não são enviados para nenhum servidor e não são compartilhados com ninguém. " +
                            "Você pode revogar o acesso a qualquer momento nas configurações do Health Connect.",
                        color = Sys.Text
                    )
                }
            }
        }
    }
}
