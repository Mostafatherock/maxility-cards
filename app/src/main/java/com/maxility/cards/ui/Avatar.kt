package com.maxility.cards.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.maxility.cards.data.CardEntity
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import java.io.File

/** The contact's photo, or their initials on a colour that stays the same for that person. */
@Composable
fun Avatar(card: CardEntity, size: Dp = 48.dp, modifier: Modifier = Modifier) {
    val label = card.name.ifBlank { card.company }
    Box(modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) {
        if (card.photoPath.isNotEmpty() && File(card.photoPath).exists()) {
            AsyncImage(
                model = File(card.photoPath), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.size(size),
            )
        } else {
            val color = Brand.AvatarColors[(label.lowercase().hashCode() and 0x7fffffff) % Brand.AvatarColors.size]
            Box(Modifier.size(size).background(color), contentAlignment = Alignment.Center) {
                Text(initials(label), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.38f).sp)
            }
        }
    }
}

fun initials(name: String): String {
    val words = name.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() && it.first().isLetterOrDigit() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words.first().take(1) + words.last().take(1)).uppercase()
    }
}

/**
 * Picture for list rows: a small card-shaped photo of the business card when [cardPhoto] is on and the
 * card has one; otherwise the contact photo or initials ([Avatar]).
 */
@Composable
fun ListPicture(card: CardEntity, cardPhoto: Boolean, size: Dp = 48.dp) {
    if (cardPhoto && card.imagePath.isNotEmpty() && File(card.imagePath).exists()) {
        AsyncImage(
            model = File(card.imagePath), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.width(size * 1.6f).height(size * 1.6f / 1.75f)
                .shadow(2.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)),
        )
    } else {
        Box(Modifier.width(if (cardPhoto) size * 1.6f else size), contentAlignment = Alignment.Center) { Avatar(card, size) }
    }
}
