package com.yttaa.booster.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yttaa.booster.ui.theme.GlassCard
import com.yttaa.booster.ui.theme.StatusPill
import com.yttaa.booster.ui.theme.YttaNeonBlue
import com.yttaa.booster.ui.theme.YttaTextSecondary
import com.yttaa.booster.ui.theme.YttaWarning

@Composable
fun PlaceholderScreen(title: String, targetStage: String, description: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Top
    ) {
        GlassCard {
            Text(
                text = title,
                color = YttaNeonBlue,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusPill("Status", "Dijadwalkan di $targetStage", YttaWarning)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = description,
                color = YttaTextSecondary,
                fontSize = 13.sp
            )
        }
    }
}
