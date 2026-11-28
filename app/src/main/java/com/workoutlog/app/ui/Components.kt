package com.workoutlog.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.workoutlog.app.WorkoutApp

@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (WorkoutApp) -> VM): VM {
    val app = LocalContext.current.applicationContext as WorkoutApp
    return viewModel(key = key, factory = viewModelFactory { initializer { create(app) } })
}

/** The "Move up" reminder badge shown on routines and exercise cards. */
@Composable
fun MoveUpBadge(modifier: Modifier = Modifier, text: String = "Move up") {
    if (arena) {
        // A terracotta tag with an ink outline.
        Row(
            modifier.background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(5.dp))
                .border(1.dp, LocalExtraColors.current.ink, RoundedCornerShape(5.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Filled.ArrowUpward, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onTertiary)
            Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiary)
        }
        return
    }
    if (gilded) {
        // A notched gold ribbon.
        Row(
            modifier.background(LocalExtraColors.current.gilt, RibbonShape).padding(horizontal = 16.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Filled.ArrowUpward, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
        }
        return
    }
    Row(
        modifier
            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Filled.ArrowUpward, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
        Text(
            text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
    }
}

fun supersetLetter(group: Int): String = ('A' + (group % 26)).toString()
