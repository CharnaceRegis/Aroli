package com.aroli.storybox.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aroli.storybox.R
import kotlin.random.Random

// Palette de l'écran « Réglages parents » : propre à cet écran, l'accueil reste noir et gris (AroliTheme).
internal val ParentText = Ivory
internal val ParentMuted = Ivory.copy(alpha = 0.65f)
// Cartes translucides : les étoiles du fond restent visibles derrière.
internal val ParentCard = Color(0xA6000000)
internal val ParentField = Color(0xFF14130F)
internal val ParentBorder = Ivory.copy(alpha = 0.4f)
internal val ParentAccent = Ivory
internal val ParentDanger = Color(0xFFFF6B6B)

private val ParentColorScheme = darkColorScheme(
    primary = ParentAccent,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = ParentText,
    surface = ParentCard,
    onSurface = ParentText,
    surfaceVariant = ParentField,
    onSurfaceVariant = ParentMuted,
    // Contour des champs de saisie au repos.
    outline = Ivory.copy(alpha = 0.45f),
    // Fond des boîtes de dialogue ouvertes depuis l'écran.
    surfaceContainerHigh = Color(0xFF1A1812),
    error = ParentDanger,
)

// Ciel en portrait : positions tirées une fois pour toutes (graine fixe), pour que le fond ne change pas d'une ouverture à l'autre.
private val ParentStars = Random(11).let { random ->
    List(30) { Star(random.nextFloat(), random.nextFloat(), 2.5f + random.nextFloat() * 4f, random.nextFloat() * 6.28f) }
}

/** Thème sombre local de l'écran : fond noir, halo ivoire et étoiles, comme l'écran de chargement. */
@Composable
internal fun ParentSettingsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ParentColorScheme) {
        // Le Surface fixe la couleur du texte : sans lui, MaterialTheme seul laisserait du noir.
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent, contentColor = ParentText) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Ivory.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(60f, 60f),
                            radius = 900f,
                        ),
                    ),
            ) {
                Starfield(Modifier.fillMaxSize().alpha(0.55f), ParentStars)
                content()
            }
        }
    }
}

@Composable
internal fun SettingsCard(
    contentPadding: PaddingValues = PaddingValues(16.dp),
    spacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = ParentCard),
        border = BorderStroke(1.dp, ParentBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

/** Icône + titre ; `detail` s'ajoute en gris après le titre, `pill` est une valeur mise en avant. */
@Composable
internal fun SettingTitle(
    iconRes: Int,
    text: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    pill: String? = null,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = ParentMuted,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(14.dp))
        // Le détail passe sous le titre, en gris : il ne casse plus la ligne au milieu d'une parenthèse.
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = ParentMuted)
        }
        if (pill != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = pill,
                color = ParentAccent,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .background(ParentAccent.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

/** Ligne de carte : titre à gauche, contrôle (interrupteur, case) à droite. */
@Composable
internal fun SettingRow(
    iconRes: Int,
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingTitle(iconRes, text, Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

/** Ligne d'action cliquable (code, Wi-Fi, cache…), à placer dans une carte sans marge. */
@Composable
internal fun ActionRow(iconRes: Int, text: String, onClick: () -> Unit, color: Color = ParentText) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (color == ParentText) ParentMuted else color,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(text, color = color, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun TileButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ParentField,
            contentColor = ParentText,
            disabledContainerColor = ParentField,
            disabledContentColor = ParentMuted.copy(alpha = 0.5f),
        ),
        border = BorderStroke(1.dp, ParentBorder),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Pastille qui déroule une liste (« Émissions : 16/16 ⌄ »). */
@Composable
internal fun DropdownChip(text: String, expanded: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(ParentField)
            .border(1.dp, ParentBorder, shape)
            .clickable(onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(8.dp))
        Icon(
            painter = painterResource(R.drawable.ic_set_expand),
            contentDescription = null,
            tint = ParentMuted,
            modifier = Modifier
                .size(20.dp)
                .rotate(if (expanded) 180f else 0f),
        )
    }
}

/** Puce de choix unique : la puce choisie est pleine ivoire. */
@Composable
internal fun GradientChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .heightIn(min = 46.dp)
            .clip(shape)
            .then(
                if (selected) Modifier.background(ParentAccent)
                else Modifier.border(1.dp, ParentBorder, shape),
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else ParentText,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** Curseur à crans dessinés en points, pouce ivoire. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ParentSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        modifier = Modifier.fillMaxWidth(),
        colors = SliderDefaults.colors(
            activeTrackColor = Ivory.copy(alpha = 0.2f),
            inactiveTrackColor = Ivory.copy(alpha = 0.2f),
            activeTickColor = Ivory.copy(alpha = 0.55f),
            inactiveTickColor = Ivory.copy(alpha = 0.55f),
        ),
        thumb = {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .shadow(10.dp, CircleShape, ambientColor = ParentAccent, spotColor = ParentAccent)
                    .background(ParentAccent, CircleShape),
            )
        },
    )
}

@Composable
internal fun parentSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = Color.Black,
    checkedTrackColor = ParentAccent,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = ParentMuted,
    uncheckedTrackColor = Color.Black,
    uncheckedBorderColor = ParentBorder,
)

@Composable
internal fun parentCheckboxColors(): CheckboxColors = CheckboxDefaults.colors(
    checkedColor = ParentAccent,
    checkmarkColor = Color.Black,
    uncheckedColor = ParentMuted,
)
